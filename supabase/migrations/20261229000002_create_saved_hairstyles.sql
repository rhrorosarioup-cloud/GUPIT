-- User-saved hairstyles and barber notes, isolated per authenticated user.
create table if not exists public.saved_hairstyles (
    id uuid primary key default gen_random_uuid(),
    user_id uuid not null references auth.users(id) on delete cascade,
    hairstyle_id text not null references public.hairstyles(id) on delete cascade,
    barber_notes text not null default '' check (char_length(barber_notes) <= 2000),
    created_at timestamptz not null default now()
);

create index if not exists idx_saved_hairstyles_user_created
    on public.saved_hairstyles (user_id, created_at desc);

alter table public.saved_hairstyles enable row level security;

revoke all on table public.saved_hairstyles from anon;
revoke all on table public.saved_hairstyles from authenticated;
grant select, insert, delete on table public.saved_hairstyles to authenticated;

drop policy if exists "Users can view own saved hairstyles" on public.saved_hairstyles;
create policy "Users can view own saved hairstyles"
    on public.saved_hairstyles
    for select
    to authenticated
    using ((select auth.uid()) = user_id);

drop policy if exists "Users can insert own saved hairstyles" on public.saved_hairstyles;
create policy "Users can insert own saved hairstyles"
    on public.saved_hairstyles
    for insert
    to authenticated
    with check ((select auth.uid()) = user_id);

drop policy if exists "Users can delete own saved hairstyles" on public.saved_hairstyles;
create policy "Users can delete own saved hairstyles"
    on public.saved_hairstyles
    for delete
    to authenticated
    using ((select auth.uid()) = user_id);
