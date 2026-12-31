-- Milestone 1A: User profiles with strict 3-role separation and daily AI usage logs.

-- 1. User profiles table (1:1 with auth.users)
create table if not exists public.profiles (
    id uuid primary key references auth.users(id) on delete cascade,
    email text not null,
    full_name text not null default '' check (char_length(full_name) <= 120),
    role text not null default 'customer' check (role in ('customer', 'barber_owner', 'system_admin')),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- Safely backfill any existing auth.users rows into public.profiles.
-- Never permit metadata to assign 'system_admin'.
insert into public.profiles (id, email, full_name, role)
select
    u.id,
    coalesce(u.email, ''),
    left(coalesce(u.raw_user_meta_data->>'full_name', ''), 120),
    case
        when u.raw_user_meta_data->>'role' in ('customer', 'barber_owner')
            then u.raw_user_meta_data->>'role'
        else 'customer'
    end
from auth.users u
on conflict (id) do nothing;

-- 2. Auth signup trigger: auto-provision profile row safely
create or replace function public.handle_new_user()
returns trigger
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_role text;
    v_full_name text;
begin
    -- Only 'customer' or 'barber_owner' may be requested at sign-up; never 'system_admin'.
    v_role := case
        when new.raw_user_meta_data->>'role' in ('customer', 'barber_owner')
            then new.raw_user_meta_data->>'role'
        else 'customer'
    end;
    v_full_name := left(coalesce(new.raw_user_meta_data->>'full_name', ''), 120);

    insert into public.profiles (id, email, full_name, role)
    values (
        new.id,
        coalesce(new.email, ''),
        v_full_name,
        v_role
    )
    on conflict (id) do nothing;

    return new;
end;
$$;

revoke all on function public.handle_new_user() from public, anon, authenticated;

drop trigger if exists on_auth_user_created on auth.users;
create trigger on_auth_user_created
    after insert on auth.users
    for each row
    execute function public.handle_new_user();

-- 3. Before-update trigger on public.profiles: maintain updated_at and block role/immutable changes
create or replace function public.handle_profiles_before_update()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
    if current_user not in ('postgres', 'supabase_admin', 'service_role') then
        if new.role is distinct from old.role then
            raise exception 'Permission denied: profile role cannot be modified by client'
                using errcode = '42501';
        end if;
        if new.email is distinct from old.email then
            raise exception 'Permission denied: profile email cannot be modified by client'
                using errcode = '42501';
        end if;
        if new.id is distinct from old.id then
            raise exception 'Permission denied: profile id cannot be modified'
                using errcode = '42501';
        end if;
        if new.created_at is distinct from old.created_at then
            raise exception 'Permission denied: profile created_at cannot be modified'
                using errcode = '42501';
        end if;
    end if;

    new.updated_at := now();
    return new;
end;
$$;

revoke all on function public.handle_profiles_before_update() from public, anon, authenticated;

drop trigger if exists on_profiles_before_update on public.profiles;
create trigger on_profiles_before_update
    before update on public.profiles
    for each row
    execute function public.handle_profiles_before_update();

-- 4. Non-recursive SECURITY DEFINER helper for system_admin RLS checks
create or replace function public.is_system_admin()
returns boolean
language sql
stable
security definer
set search_path = ''
as $$
    select exists (
        select 1
        from public.profiles
        where id = (select auth.uid())
          and role = 'system_admin'
    );
$$;

revoke all on function public.is_system_admin() from public, anon;
grant execute on function public.is_system_admin() to authenticated, service_role;

-- 5. Strict least-privilege RLS on public.profiles
alter table public.profiles enable row level security;

revoke all on table public.profiles from public, anon, authenticated;
grant select, insert, update, delete on table public.profiles to service_role;
grant select on table public.profiles to authenticated;
grant update (full_name) on table public.profiles to authenticated;

drop policy if exists "Users can view own profile" on public.profiles;
create policy "Users can view own profile"
    on public.profiles
    for select
    to authenticated
    using ((select auth.uid()) = id);

drop policy if exists "System admins can view all profiles" on public.profiles;
create policy "System admins can view all profiles"
    on public.profiles
    for select
    to authenticated
    using (public.is_system_admin());

drop policy if exists "Users can update own profile" on public.profiles;
create policy "Users can update own profile"
    on public.profiles
    for update
    to authenticated
    using ((select auth.uid()) = id)
    with check ((select auth.uid()) = id);

-- 6. AI usage logs for Asia/Manila daily per-user quota tracking
create table if not exists public.ai_usage_logs (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    request_type text not null check (request_type in ('full_scan', 'profile_override')),
    created_at timestamptz not null default now()
);

create index if not exists idx_ai_usage_logs_user_type_created
    on public.ai_usage_logs (user_id, request_type, created_at desc);

-- Strict RLS: users may only read their own logs; inserts occur exclusively via service_role.
alter table public.ai_usage_logs enable row level security;

revoke all on table public.ai_usage_logs from public, anon, authenticated;
grant select, insert, delete on table public.ai_usage_logs to service_role;
grant select on table public.ai_usage_logs to authenticated;

drop policy if exists "Users can view own AI usage logs" on public.ai_usage_logs;
create policy "Users can view own AI usage logs"
    on public.ai_usage_logs
    for select
    to authenticated
    using ((select auth.uid()) = user_id);

-- 7. Atomic service_role-only reservation RPC to eliminate TOCTOU race on the 5/day full_scan cap
create or replace function public.reserve_ai_full_scan(
    p_user_id uuid,
    p_day_start timestamptz,
    p_resets_at timestamptz,
    p_daily_limit integer default 5
)
returns table (
    allowed boolean,
    log_id uuid,
    used_today integer
)
language plpgsql
security definer
set search_path = ''
as $$
declare
    v_count integer;
    v_log_id uuid;
begin
    perform pg_advisory_xact_lock(hashtextextended(p_user_id::text, 0));

    select count(*)::integer
    into v_count
    from public.ai_usage_logs
    where user_id = p_user_id
      and request_type = 'full_scan'
      and created_at >= p_day_start
      and created_at < p_resets_at;

    if v_count >= p_daily_limit then
        return query select false, null::uuid, v_count;
        return;
    end if;

    insert into public.ai_usage_logs (user_id, request_type)
    values (p_user_id, 'full_scan')
    returning id into v_log_id;

    return query select true, v_log_id, v_count + 1;
end;
$$;

revoke all on function public.reserve_ai_full_scan(uuid, timestamptz, timestamptz, integer)
    from public, anon, authenticated;
grant execute on function public.reserve_ai_full_scan(uuid, timestamptz, timestamptz, integer)
    to service_role;
