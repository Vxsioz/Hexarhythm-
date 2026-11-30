-- Hexarhythm profile enhancements.
-- Run once in Supabase Dashboard > SQL Editor after the existing community upload setup.

alter table public.hexarhythm_profiles
  add column if not exists avatar_url text,
  add column if not exists description varchar(300) not null default '',
  add column if not exists pronouns varchar(40) not null default '';

drop policy if exists "Users can update their own public profile" on public.hexarhythm_profiles;
create policy "Users can update their own public profile"
on public.hexarhythm_profiles for update to authenticated
using (auth.uid() = auth_user_id)
with check (auth.uid() = auth_user_id);

grant update (username, description, pronouns, avatar_url)
on public.hexarhythm_profiles to authenticated;

create or replace function public.sync_hexarhythm_profile_email()
returns trigger
language plpgsql
security definer
set search_path = public
as $$
begin
  if new.email is distinct from old.email then
    update public.hexarhythm_profiles set email = new.email where auth_user_id = new.id;
  end if;
  return new;
end;
$$;

drop trigger if exists on_auth_user_email_changed_hexarhythm on auth.users;
create trigger on_auth_user_email_changed_hexarhythm
after update of email on auth.users
for each row execute function public.sync_hexarhythm_profile_email();

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('profile-avatars', 'profile-avatars', true, 5242880, array['image/jpeg','image/png','image/webp'])
on conflict (id) do update set public = true, file_size_limit = 5242880;

drop policy if exists "Public can view profile avatars" on storage.objects;
create policy "Public can view profile avatars"
on storage.objects for select using (bucket_id = 'profile-avatars');

drop policy if exists "Users can upload their own profile avatar" on storage.objects;
create policy "Users can upload their own profile avatar"
on storage.objects for insert to authenticated
with check (bucket_id = 'profile-avatars' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "Users can update their own profile avatar" on storage.objects;
create policy "Users can update their own profile avatar"
on storage.objects for update to authenticated
using (bucket_id = 'profile-avatars' and (storage.foldername(name))[1] = auth.uid()::text)
with check (bucket_id = 'profile-avatars' and (storage.foldername(name))[1] = auth.uid()::text);

drop policy if exists "Users can delete their own profile avatar" on storage.objects;
create policy "Users can delete their own profile avatar"
on storage.objects for delete to authenticated
using (bucket_id = 'profile-avatars' and (storage.foldername(name))[1] = auth.uid()::text);

revoke select on public.hexarhythm_profiles from authenticated;
grant select (auth_user_id, public_user_id, username, avatar_url, description, pronouns)
on public.hexarhythm_profiles to authenticated;

create or replace view public.hexarhythm_public_profiles
with (security_invoker = true)
as
select auth_user_id, public_user_id, username, avatar_url, description, pronouns
from public.hexarhythm_profiles;

grant select on public.hexarhythm_public_profiles to authenticated;
