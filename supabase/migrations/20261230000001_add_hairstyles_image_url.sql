-- Add nullable reference blueprint image URL to public.hairstyles.
alter table public.hairstyles
    add column if not exists image_url text;
