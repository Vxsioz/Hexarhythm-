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
  rights_confirmed boolean not null default false,
  star_count integer not null default 0 check (star_count >= 0),
  created_at timestamptz not null default now()
);

-- Add this before creating the insert policy so rerunning setup on an older project is safe.
alter table public.community_tracks
  add column if not exists rights_confirmed boolean not null default false;

create table if not exists public.community_track_stars (
  track_id uuid not null references public.community_tracks(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (track_id, user_id)
);

alter table public.community_tracks enable row level security;
alter table public.community_track_stars enable row level security;

drop policy if exists "Anyone can read public community tracks" on public.community_tracks;
create policy "Anyone can read public community tracks"
on public.community_tracks for select using (true);

drop policy if exists "Authenticated users can publish their own tracks" on public.community_tracks;
create policy "Authenticated users can publish their own tracks"
on public.community_tracks for insert to authenticated
with check (auth.uid() = uploader_id and rights_confirmed = true);

drop policy if exists "Owners can delete their own tracks" on public.community_tracks;
create policy "Owners can delete their own tracks"
on public.community_tracks for delete to authenticated
using (auth.uid() = uploader_id);

drop policy if exists "Anyone can read star rows" on public.community_track_stars;
drop policy if exists "Users can read their own stars" on public.community_track_stars;
create policy "Users can read their own stars"
on public.community_track_stars for select to authenticated using (auth.uid() = user_id);

drop policy if exists "Users can star as themselves" on public.community_track_stars;
create policy "Users can star as themselves"
on public.community_track_stars for insert to authenticated
with check (auth.uid() = user_id);

drop policy if exists "Users can remove their own stars" on public.community_track_stars;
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

drop policy if exists "Public can stream community audio" on storage.objects;
create policy "Public can stream community audio"
on storage.objects for select
using (bucket_id = 'community-audio');

drop policy if exists "Authenticated users can upload to their own folder" on storage.objects;
create policy "Authenticated users can upload to their own folder"
on storage.objects for insert to authenticated
with check (bucket_id = 'community-audio' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "Owners can delete their own community audio" on storage.objects;
create policy "Owners can delete their own community audio"
on storage.objects for delete to authenticated
using (bucket_id = 'community-audio' and (storage.foldername(name))[1] = auth.uid()::text);

grant select, insert, delete on public.community_tracks to anon, authenticated;
grant select, insert, delete on public.community_track_stars to anon, authenticated;

-- User reports are private to the reporter; moderation can be handled securely
-- from the Supabase dashboard without exposing an admin key in the Android app.
create table if not exists public.community_track_reports (
  id uuid primary key default gen_random_uuid(),
  track_id uuid not null references public.community_tracks(id) on delete cascade,
  reporter_id uuid not null references auth.users(id) on delete cascade,
  reason text not null check (char_length(reason) between 5 and 300),
  created_at timestamptz not null default now(),
  unique (track_id, reporter_id)
);

alter table public.community_track_reports enable row level security;
drop policy if exists "Users can submit reports as themselves" on public.community_track_reports;
create policy "Users can submit reports as themselves"
on public.community_track_reports for insert to authenticated
with check (auth.uid() = reporter_id);
drop policy if exists "Users can read their own reports" on public.community_track_reports;
create policy "Users can read their own reports"
on public.community_track_reports for select to authenticated
using (auth.uid() = reporter_id);

grant select, insert on public.community_track_reports to authenticated;


-- Optional Hexarhythm accounts. Public IDs are allocated atomically from 0000 to 9999.
-- Enable Supabase Dashboard > Authentication > Providers > Email > Confirm email.
create sequence if not exists public.hexarhythm_public_id_seq
  start with 0 minvalue 0 maxvalue 9999 no cycle;

create table if not exists public.hexarhythm_profiles (
  auth_user_id uuid primary key references auth.users(id) on delete cascade,
  public_user_id char(4) not null unique,
  username varchar(24) not null check (char_length(username) between 3 and 24),
  email text not null unique,
  age smallint not null check (age between 13 and 120),
  terms_accepted boolean not null check (terms_accepted = true),
  terms_accepted_at timestamptz not null,
  created_at timestamptz not null default now()
);

alter table public.hexarhythm_profiles enable row level security;
drop policy if exists "Users can read their own Hexarhythm profile" on public.hexarhythm_profiles;
create policy "Users can read their own Hexarhythm profile"
on public.hexarhythm_profiles for select to authenticated
using (auth.uid() = auth_user_id);
grant select on public.hexarhythm_profiles to authenticated;

create or replace function public.create_hexarhythm_profile()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
declare
  assigned_id text;
  profile_data jsonb;
begin
  profile_data := coalesce(new.raw_user_meta_data, '{}'::jsonb);
  if coalesce(profile_data->>'terms_accepted', 'false') <> 'true' then
    raise exception 'Terms acceptance is required';
  end if;
  if coalesce(new.email, '') !~* '^[A-Z0-9._%+-]+@gmail[.]com$' then
    raise exception 'A Gmail address is required';
  end if;
  assigned_id := lpad(nextval('public.hexarhythm_public_id_seq')::text, 4, '0');
  insert into public.hexarhythm_profiles(
    auth_user_id, public_user_id, username, email, age, terms_accepted, terms_accepted_at
  ) values (
    new.id, assigned_id,
    left(coalesce(profile_data->>'username', ''), 24),
    new.email,
    (profile_data->>'age')::smallint,
    true,
    coalesce((profile_data->>'terms_accepted_at')::timestamptz, now())
  );
  return new;
end;
$$;

drop trigger if exists on_auth_user_created_hexarhythm_profile on auth.users;
create trigger on_auth_user_created_hexarhythm_profile
after insert on auth.users
for each row execute function public.create_hexarhythm_profile();


-- Public profile directory exposes only public identifiers and usernames.
-- The view uses caller permissions and the underlying table's RLS policy.
alter table public.community_tracks
  add column if not exists profile_visible boolean not null default true,
  add column if not exists plays_count integer not null default 0 check (plays_count >= 0),
  add column if not exists rights_confirmed boolean not null default false;

-- New uploads must persist the uploader's rights attestation. Existing rows remain unconfirmed.

revoke select on public.hexarhythm_profiles from authenticated;
grant select (auth_user_id, public_user_id, username)
on public.hexarhythm_profiles to authenticated;

drop policy if exists "Authenticated users can view public profile directory"
on public.hexarhythm_profiles;
create policy "Authenticated users can view public profile directory"
on public.hexarhythm_profiles
for select to authenticated
using (true);

create or replace view public.hexarhythm_public_profiles
with (security_invoker = true)
as
select auth_user_id, public_user_id, username
from public.hexarhythm_profiles;

grant select on public.hexarhythm_public_profiles to authenticated;

-- Unique listeners, not raw repeat taps, contribute to popularity.
create table if not exists public.community_track_plays (
  track_id uuid not null references public.community_tracks(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (track_id, user_id)
);
alter table public.community_track_plays enable row level security;
drop policy if exists "Users can record own unique plays" on public.community_track_plays;
create policy "Users can record own unique plays"
on public.community_track_plays for insert to authenticated
with check (auth.uid() = user_id);
drop policy if exists "Users can read own play records" on public.community_track_plays;
create policy "Users can read own play records"
on public.community_track_plays for select to authenticated
using (auth.uid() = user_id);
grant insert, select on public.community_track_plays to authenticated;

create or replace function public.update_community_track_play_count()
returns trigger language plpgsql security definer set search_path = public as $$
begin
  update public.community_tracks
  set plays_count = plays_count + 1
  where id = new.track_id;
  return new;
end;
$$;
drop trigger if exists community_track_play_count_insert on public.community_track_plays;
create trigger community_track_play_count_insert
after insert on public.community_track_plays
for each row execute function public.update_community_track_play_count();

-- Only the uploader may change whether their upload is shown on their profile.
drop policy if exists "Owners can update profile visibility" on public.community_tracks;
create policy "Owners can update profile visibility"
on public.community_tracks for update to authenticated
using (auth.uid() = uploader_id)
with check (auth.uid() = uploader_id);
grant update (profile_visible) on public.community_tracks to authenticated;
