-- Run in Supabase Dashboard > SQL Editor before using the updated community upload flow.
-- Existing uploads remain unconfirmed because the old schema did not persist the rights checkbox.
-- New uploads must submit rights_confirmed = true.
alter table public.community_tracks
  add column if not exists rights_confirmed boolean not null default false;

drop policy if exists "Authenticated users can publish their own tracks" on public.community_tracks;
create policy "Authenticated users can publish their own tracks"
on public.community_tracks for insert to authenticated
with check (auth.uid() = uploader_id and rights_confirmed = true);

-- The existing update grant only permits profile_visible, so clients cannot edit this attestation.
