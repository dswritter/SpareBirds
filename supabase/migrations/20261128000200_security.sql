-- Row-level security and column privileges.
-- Rule of thumb: clients read through RLS, and every state change that involves
-- another person (booking, confirming, attendance, reviews) goes through the
-- SECURITY DEFINER functions in the next migration. Direct writes are limited
-- to a user's own rows and to an explicit allow-list of columns.

-- Start from zero: Supabase grants broad table privileges to anon/authenticated by default.
revoke all on all tables in schema public from anon, authenticated;
alter default privileges in schema public revoke all on tables from anon, authenticated;
alter default privileges in schema public revoke execute on functions from public, anon, authenticated;

alter table public.profiles        enable row level security;
alter table public.profile_private enable row level security;
alter table public.preferences     enable row level security;
alter table public.slots           enable row level security;
alter table public.applications    enable row level security;
alter table public.reviews         enable row level security;
alter table public.saved_workers   enable row level security;
alter table public.community_posts enable row level security;
alter table public.post_likes      enable row level security;
alter table public.post_replies    enable row level security;
alter table public.notifications   enable row level security;

-- ---------------------------------------------------------------- profiles
-- Public card: anyone (guests included) can read. is_business / id_verified are never client-writable.
grant select on public.profiles to anon, authenticated;
grant update (display_name, business_name, bio, avatar_path, home_area, city, skills, languages)
  on public.profiles to authenticated;

create policy profiles_read on public.profiles for select to anon, authenticated using (true);
create policy profiles_update_own on public.profiles for update to authenticated
  using (id = (select auth.uid())) with check (id = (select auth.uid()));

-- ---------------------------------------------------------------- profile_private (owner only)
grant select, update (gender, home_location, emergency_contact_name, emergency_contact_phone)
  on public.profile_private to authenticated;

create policy private_read_own on public.profile_private for select to authenticated
  using (user_id = (select auth.uid()));
create policy private_update_own on public.profile_private for update to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

-- ---------------------------------------------------------------- preferences (owner only)
grant select, update (scope, radius_km, categories, availability, min_pay, women_safe_first)
  on public.preferences to authenticated;

create policy prefs_read_own on public.preferences for select to authenticated
  using (user_id = (select auth.uid()));
create policy prefs_update_own on public.preferences for update to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

-- ---------------------------------------------------------------- slots
-- Exact location, street address and report note are hidden column-wise; they are
-- revealed by slot_details() to the poster and confirmed people only (home-tuition safety).
grant select (id, poster_id, title, description, category, starts_at, ends_at, is_remote,
              area_text, city, pay_per_person, seats, booking_mode, policy, status,
              boosted_until, created_at, updated_at)
  on public.slots to anon, authenticated;
-- Slots are created through create_slot(lat, lng, ...) so native clients never hand-format geography.
grant update (title, description, report_note) on public.slots to authenticated;

create policy slots_read on public.slots for select to anon, authenticated
  using (status <> 'draft' or poster_id = (select auth.uid()));
create policy slots_update_own on public.slots for update to authenticated
  using (poster_id = (select auth.uid()) and status in ('draft', 'open', 'full'))
  with check (poster_id = (select auth.uid()));

-- ---------------------------------------------------------------- applications
-- Visible to the applicant and to the slot's poster. Writes happen only via functions.
grant select on public.applications to authenticated;

create policy applications_read on public.applications for select to authenticated
  using (
    applicant_id = (select auth.uid())
    or exists (select 1 from public.slots s where s.id = slot_id and s.poster_id = (select auth.uid()))
  );

-- ---------------------------------------------------------------- reviews (public read, write via leave_review)
grant select on public.reviews to anon, authenticated;
create policy reviews_read on public.reviews for select to anon, authenticated using (true);

-- ---------------------------------------------------------------- saved workers (poster's own list)
grant select, insert, delete on public.saved_workers to authenticated;
create policy saved_read_own on public.saved_workers for select to authenticated
  using (poster_id = (select auth.uid()));
create policy saved_insert_own on public.saved_workers for insert to authenticated
  with check (poster_id = (select auth.uid()));
create policy saved_delete_own on public.saved_workers for delete to authenticated
  using (poster_id = (select auth.uid()));

-- ---------------------------------------------------------------- community
grant select on public.community_posts, public.post_likes, public.post_replies to anon, authenticated;
grant insert (author_id, kind, title, body, linked_slot_id, city, area_text) on public.community_posts to authenticated;
grant update (title, body) on public.community_posts to authenticated;
grant delete on public.community_posts to authenticated;
grant insert (post_id, user_id) on public.post_likes to authenticated;
grant delete on public.post_likes to authenticated;
grant insert (post_id, author_id, body) on public.post_replies to authenticated;
grant delete on public.post_replies to authenticated;

create policy posts_read on public.community_posts for select to anon, authenticated using (true);
create policy posts_insert_own on public.community_posts for insert to authenticated
  with check (
    author_id = (select auth.uid())
    -- a post may only link a slot the author posted
    and (linked_slot_id is null or exists (
      select 1 from public.slots s where s.id = linked_slot_id and s.poster_id = (select auth.uid())))
  );
create policy posts_update_own on public.community_posts for update to authenticated
  using (author_id = (select auth.uid())) with check (author_id = (select auth.uid()));
create policy posts_delete_own on public.community_posts for delete to authenticated
  using (author_id = (select auth.uid()));

create policy likes_read on public.post_likes for select to anon, authenticated using (true);
create policy likes_insert_own on public.post_likes for insert to authenticated
  with check (user_id = (select auth.uid()));
create policy likes_delete_own on public.post_likes for delete to authenticated
  using (user_id = (select auth.uid()));

create policy replies_read on public.post_replies for select to anon, authenticated using (true);
create policy replies_insert_own on public.post_replies for insert to authenticated
  with check (author_id = (select auth.uid()));
create policy replies_delete_own on public.post_replies for delete to authenticated
  using (author_id = (select auth.uid()));

-- ---------------------------------------------------------------- notifications (own inbox)
grant select, update (read_at) on public.notifications to authenticated;
create policy notif_read_own on public.notifications for select to authenticated
  using (user_id = (select auth.uid()));
create policy notif_update_own on public.notifications for update to authenticated
  using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));

-- ---------------------------------------------------------------- storage buckets
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values
  ('avatars', 'avatars', true, 2097152, array['image/jpeg', 'image/png', 'image/webp']),
  ('id-documents', 'id-documents', false, 5242880, array['image/jpeg', 'image/png', 'application/pdf'])
on conflict (id) do nothing;

-- Objects live under "<user_id>/<random-uuid>.<ext>"; users can only write inside their own folder.
create policy avatars_read on storage.objects for select to anon, authenticated
  using (bucket_id = 'avatars');
create policy avatars_write_own on storage.objects for insert to authenticated
  with check (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy avatars_update_own on storage.objects for update to authenticated
  using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);
create policy avatars_delete_own on storage.objects for delete to authenticated
  using (bucket_id = 'avatars' and (storage.foldername(name))[1] = (select auth.uid())::text);

-- ID documents: upload-only for the owner; reading is reserved for the verification
-- pipeline (service role), so a leaked session cannot download them back.
create policy iddocs_insert_own on storage.objects for insert to authenticated
  with check (bucket_id = 'id-documents' and (storage.foldername(name))[1] = (select auth.uid())::text);
