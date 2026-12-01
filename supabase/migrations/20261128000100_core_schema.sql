-- SpareBirds core schema
-- One account type for everyone. `is_business` accounts can only post.
-- Money is stored as whole rupees (integer). Times are timestamptz (UTC); clients render in Asia/Kolkata.

create extension if not exists postgis with schema extensions;

-- ---------------------------------------------------------------- enums
create type public.slot_category as enum ('events', 'promo', 'tuition', 'remote');
create type public.slot_status as enum ('draft', 'open', 'full', 'locked', 'completed', 'cancelled');
create type public.booking_mode as enum ('instant', 'approve');           -- "Book slot" vs "Apply"
create type public.booking_policy as enum ('anyone_verified', 'women_only', 'saved_only');
create type public.application_status as enum (
  'applied',      -- approve-mode, waiting for poster
  'confirmed',    -- holds a seat
  'waitlisted',   -- slot full; ordered by waitlist_pos
  'declined',     -- poster passed
  'withdrawn',    -- applicant cancelled in time
  'late_cancel',  -- applicant cancelled inside the cancellation window (hurts show-up rate)
  'completed',    -- poster marked done
  'no_show'       -- poster marked absent (hurts show-up rate)
);
create type public.payment_status as enum ('unpaid', 'paid_upi', 'paid_cash');
create type public.post_kind as enum ('story', 'tip', 'shoutout', 'question');
create type public.explore_scope as enum ('nearby', 'city', 'remote');

-- ---------------------------------------------------------------- profiles (public)
create table public.profiles (
  id             uuid primary key references auth.users (id) on delete cascade,
  display_name   text not null check (char_length(display_name) between 1 and 80),
  is_business    boolean not null default false,
  business_name  text check (business_name is null or char_length(business_name) between 1 and 120),
  bio            text check (bio is null or char_length(bio) <= 600),
  avatar_path    text,
  home_area      text check (home_area is null or char_length(home_area) <= 120),
  city           text check (city is null or char_length(city) <= 80),
  skills         text[] not null default '{}',
  languages      text[] not null default '{}',
  id_verified    boolean not null default false,   -- set only by the verification pipeline (service role)
  created_at     timestamptz not null default now(),
  updated_at     timestamptz not null default now(),
  constraint business_needs_name check (not is_business or business_name is not null)
);
comment on column public.profiles.is_business is 'Chosen once at sign-up ("I''m a business"). Business accounts post only and never apply.';

-- ---------------------------------------------------------------- private profile data (owner only)
create table public.profile_private (
  user_id        uuid primary key references public.profiles (id) on delete cascade,
  gender         text check (gender in ('female', 'male', 'nonbinary', 'undisclosed')),
  home_location  extensions.geography(point, 4326),
  emergency_contact_name  text check (emergency_contact_name is null or char_length(emergency_contact_name) <= 80),
  emergency_contact_phone text check (emergency_contact_phone is null or emergency_contact_phone ~ '^\+[1-9][0-9]{7,14}$'),
  updated_at     timestamptz not null default now()
);
comment on table public.profile_private is 'Never exposed to other users. Gender is only read server-side to enforce women_only slots.';

-- ---------------------------------------------------------------- explore preferences
create table public.preferences (
  user_id          uuid primary key references public.profiles (id) on delete cascade,
  scope            public.explore_scope not null default 'nearby',
  radius_km        smallint not null default 5 check (radius_km between 1 and 50),
  categories       public.slot_category[] not null default '{events,promo,tuition,remote}',
  -- 7 days x 3 parts (morning, afternoon, evening) as a 21-char string of 0/1, Monday first.
  availability     text not null default '000000000000000111111' check (availability ~ '^[01]{21}$'),
  min_pay          integer not null default 0 check (min_pay >= 0),
  women_safe_first boolean not null default false,
  updated_at       timestamptz not null default now()
);

-- ---------------------------------------------------------------- slots
create table public.slots (
  id              uuid primary key default gen_random_uuid(),
  poster_id       uuid not null references public.profiles (id) on delete cascade,
  title           text not null check (char_length(title) between 4 and 120),
  description     text check (description is null or char_length(description) <= 2000),
  category        public.slot_category not null,
  starts_at       timestamptz not null,
  ends_at         timestamptz not null,
  is_remote       boolean not null default false,
  location        extensions.geography(point, 4326),
  address_text    text check (address_text is null or char_length(address_text) <= 200),
  area_text       text check (area_text is null or char_length(area_text) <= 120),
  city            text check (city is null or char_length(city) <= 80),
  report_note     text check (report_note is null or char_length(report_note) <= 300),
  pay_per_person  integer not null check (pay_per_person between 0 and 100000),
  seats           smallint not null check (seats between 1 and 200),
  booking_mode    public.booking_mode not null default 'instant',
  policy          public.booking_policy not null default 'anyone_verified',
  status          public.slot_status not null default 'open',
  boosted_until   timestamptz,
  created_at      timestamptz not null default now(),
  updated_at      timestamptz not null default now(),
  constraint slot_time_order check (ends_at > starts_at),
  constraint slot_max_length check (ends_at - starts_at <= interval '16 hours'),
  constraint slot_place check (is_remote or location is not null)
);
create index slots_location_gix on public.slots using gist (location);
create index slots_starts_idx   on public.slots (starts_at) where status in ('open', 'full');
create index slots_poster_idx   on public.slots (poster_id, starts_at desc);

-- ---------------------------------------------------------------- applications / bookings
create table public.applications (
  id              uuid primary key default gen_random_uuid(),
  slot_id         uuid not null references public.slots (id) on delete cascade,
  applicant_id    uuid not null references public.profiles (id) on delete cascade,
  status          public.application_status not null,
  seat_no         smallint,
  waitlist_pos    integer,
  note            text check (note is null or char_length(note) <= 300),
  payment_status  public.payment_status not null default 'unpaid',
  completed_at    timestamptz,
  created_at      timestamptz not null default now(),
  updated_at      timestamptz not null default now(),
  unique (slot_id, applicant_id),
  constraint seat_only_when_confirmed check (seat_no is null or status in ('confirmed', 'completed', 'no_show'))
);
create unique index applications_seat_uq on public.applications (slot_id, seat_no) where seat_no is not null;
create index applications_applicant_idx on public.applications (applicant_id, created_at desc);

-- ---------------------------------------------------------------- reviews (both directions)
create table public.reviews (
  id          uuid primary key default gen_random_uuid(),
  slot_id     uuid not null references public.slots (id) on delete cascade,
  author_id   uuid not null references public.profiles (id) on delete cascade,
  subject_id  uuid not null references public.profiles (id) on delete cascade,
  rating      smallint not null check (rating between 1 and 5),
  body        text check (body is null or char_length(body) <= 600),
  created_at  timestamptz not null default now(),
  unique (slot_id, author_id, subject_id),
  constraint no_self_review check (author_id <> subject_id)
);
create index reviews_subject_idx on public.reviews (subject_id, created_at desc);

-- ---------------------------------------------------------------- saved workers ("regulars")
create table public.saved_workers (
  poster_id  uuid not null references public.profiles (id) on delete cascade,
  worker_id  uuid not null references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (poster_id, worker_id),
  constraint no_self_save check (poster_id <> worker_id)
);

-- ---------------------------------------------------------------- community
create table public.community_posts (
  id              uuid primary key default gen_random_uuid(),
  author_id       uuid not null references public.profiles (id) on delete cascade,
  kind            public.post_kind not null,
  title           text not null check (char_length(title) between 4 and 160),
  body            text check (body is null or char_length(body) <= 4000),
  linked_slot_id  uuid references public.slots (id) on delete set null,
  city            text,
  area_text       text,
  created_at      timestamptz not null default now(),
  updated_at      timestamptz not null default now()
);
create index community_posts_created_idx on public.community_posts (created_at desc);

create table public.post_likes (
  post_id    uuid not null references public.community_posts (id) on delete cascade,
  user_id    uuid not null references public.profiles (id) on delete cascade,
  created_at timestamptz not null default now(),
  primary key (post_id, user_id)
);

create table public.post_replies (
  id         uuid primary key default gen_random_uuid(),
  post_id    uuid not null references public.community_posts (id) on delete cascade,
  author_id  uuid not null references public.profiles (id) on delete cascade,
  body       text not null check (char_length(body) between 1 and 2000),
  created_at timestamptz not null default now()
);
create index post_replies_post_idx on public.post_replies (post_id, created_at);

-- ---------------------------------------------------------------- notifications (outbox for email/push)
create table public.notifications (
  id          uuid primary key default gen_random_uuid(),
  user_id     uuid not null references public.profiles (id) on delete cascade,
  kind        text not null check (kind in (
                'booking_confirmed', 'application_received', 'application_confirmed',
                'application_declined', 'waitlist_promoted', 'slot_reminder',
                'slot_cancelled', 'slot_completed', 'review_received')),
  slot_id     uuid references public.slots (id) on delete cascade,
  payload     jsonb not null default '{}',
  read_at     timestamptz,
  emailed_at  timestamptz,
  created_at  timestamptz not null default now()
);
create index notifications_user_idx on public.notifications (user_id, created_at desc);

-- ---------------------------------------------------------------- updated_at trigger
create or replace function public.touch_updated_at() returns trigger
language plpgsql set search_path = '' as $$
begin
  new.updated_at := now();
  return new;
end $$;

create trigger profiles_touch     before update on public.profiles        for each row execute function public.touch_updated_at();
create trigger private_touch      before update on public.profile_private for each row execute function public.touch_updated_at();
create trigger preferences_touch  before update on public.preferences     for each row execute function public.touch_updated_at();
create trigger slots_touch        before update on public.slots           for each row execute function public.touch_updated_at();
create trigger applications_touch before update on public.applications    for each row execute function public.touch_updated_at();
create trigger posts_touch        before update on public.community_posts for each row execute function public.touch_updated_at();

-- ---------------------------------------------------------------- new user -> profile
-- Sign-up metadata (from the client): display_name, is_business, business_name.
create or replace function public.handle_new_user() returns trigger
language plpgsql security definer set search_path = '' as $$
declare
  meta jsonb := coalesce(new.raw_user_meta_data, '{}'::jsonb);
  is_biz boolean := coalesce((meta ->> 'is_business')::boolean, false);
  name text := nullif(btrim(coalesce(meta ->> 'display_name', meta ->> 'full_name', '')), '');
  biz_name text := nullif(btrim(coalesce(meta ->> 'business_name', '')), '');
begin
  insert into public.profiles (id, display_name, is_business, business_name)
  values (
    new.id,
    left(coalesce(case when is_biz then biz_name end, name, 'New member'), 80),
    is_biz and biz_name is not null,
    case when is_biz then left(biz_name, 120) end
  );
  insert into public.profile_private (user_id) values (new.id);
  insert into public.preferences (user_id) values (new.id);
  return new;
end $$;

create trigger on_auth_user_created
  after insert on auth.users
  for each row execute function public.handle_new_user();
