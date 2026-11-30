-- Public profile discovery must work before sign-in.
-- The view uses security_invoker, so anon also needs narrowly scoped base-table
-- column privileges and an RLS policy. Email and age remain inaccessible.
grant select (auth_user_id, public_user_id, username, avatar_url, description, pronouns)
on public.hexarhythm_profiles to anon;

drop policy if exists "Anyone can view public profile directory" on public.hexarhythm_profiles;
create policy "Anyone can view public profile directory"
on public.hexarhythm_profiles
for select to anon
using (true);

grant select on public.hexarhythm_public_profiles to anon;
