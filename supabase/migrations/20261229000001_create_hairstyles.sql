-- Public read-only hairstyle catalog for GUPIT.
create table if not exists public.hairstyles (
    id text primary key check (id ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    name text not null check (length(trim(name)) > 0),
    face_shapes text[] not null check (
        cardinality(face_shapes) > 0
        and array_position(face_shapes, null) is null
        and face_shapes <@ array['oval', 'round', 'square', 'oblong', 'heart', 'diamond', 'triangle']::text[]
    ),
    hair_types text[] not null check (
        cardinality(hair_types) > 0
        and array_position(hair_types, null) is null
        and hair_types <@ array['straight', 'wavy', 'curly', 'coily']::text[]
    ),
    length text not null check (length in ('short', 'medium', 'long')),
    maintenance text not null check (maintenance in ('low', 'medium', 'high')),
    description text not null check (length(trim(description)) > 0),
    styling_tips text not null check (length(trim(styling_tips)) > 0)
);

create index if not exists idx_hairstyles_face_shapes
    on public.hairstyles using gin (face_shapes);

create index if not exists idx_hairstyles_hair_types
    on public.hairstyles using gin (hair_types);

alter table public.hairstyles enable row level security;

revoke all on table public.hairstyles from anon, authenticated;
grant select on table public.hairstyles to anon, authenticated;

drop policy if exists "Hairstyles are publicly readable" on public.hairstyles;
create policy "Hairstyles are publicly readable"
    on public.hairstyles
    for select
    to anon, authenticated
    using (true);
