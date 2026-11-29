-- Run this once in Supabase Dashboard > SQL Editor.
-- Community uploads are public; only authenticated owners may publish or delete their own rows.
create extension if not exists pgcrypto;

create table if not exists public.community_tracks (
  id uuid primary key default gen_random_uuid(),
  uploader_id uuid not null references auth.users(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 100),
  artist text not null check (char_length(artist) between 1 and 100),
  storage_path text not null unique,
  duration_seconds integer not null check (duration_seconds between 1 and 600),
  star_count integer not null default 0 check (star_count >= 0),
  created_at timestamptz not null default now()
);

create table if not exists public.community_track_stars (
  track_id uuid not null references public.community_tracks(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (track_id, user_id)
);

alter table public.community_tracks enable row level security;
alter table public.community_track_stars enable row level security;

create policy "Anyone can read public community tracks"
on public.community_tracks for select using (true);

create policy "Authenticated users can publish their own tracks"
on public.community_tracks for insert to authenticated
with check (auth.uid() = uploader_id);

create policy "Owners can delete their own tracks"
on public.community_tracks for delete to authenticated
using (auth.uid() = uploader_id);

create policy "Anyone can read star rows"
on public.community_track_stars for select using (true);

create policy "Users can star as themselves"
on public.community_track_stars for insert to authenticated
with check (auth.uid() = user_id);

create policy "Users can remove their own stars"
on public.community_track_stars for delete to authenticated
using (auth.uid() = user_id);

create or replace function public.update_community_track_star_count()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  if (tg_op = 'INSERT') then
    update public.community_tracks set star_count = star_count + 1 where id = new.track_id;
    return new;
  elsif (tg_op = 'DELETE') then
    update public.community_tracks set star_count = greatest(0, star_count - 1) where id = old.track_id;
    return old;
  end if;
  return null;
end;
$$;

drop trigger if exists community_track_star_count_insert on public.community_track_stars;
create trigger community_track_star_count_insert after insert on public.community_track_stars
for each row execute function public.update_community_track_star_count();

drop trigger if exists community_track_star_count_delete on public.community_track_stars;
create trigger community_track_star_count_delete after delete on public.community_track_stars
for each row execute function public.update_community_track_star_count();

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('community-audio', 'community-audio', true, 47185920,
  array['audio/mpeg','audio/mp4','audio/aac','audio/wav','audio/ogg','audio/flac','audio/x-flac','audio/webm','application/octet-stream'])
on conflict (id) do update set public = true, file_size_limit = 47185920;

create policy "Public can stream community audio"
on storage.objects for select
using (bucket_id = 'community-audio');

create policy "Authenticated users can upload to their own folder"
on storage.objects for insert to authenticated
with check (bucket_id = 'community-audio' and (storage.foldername(name))[1] = auth.uid()::text);

create policy "Owners can delete their own community audio"
on storage.objects for delete to authenticated
using (bucket_id = 'community-audio' and (storage.foldername(name))[1] = auth.uid()::text);
