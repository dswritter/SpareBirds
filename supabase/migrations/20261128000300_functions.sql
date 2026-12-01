-- SpareBirds RPC surface. Web (supabase-js), Android (supabase-kt) and iOS (supabase-swift)
-- all call these through PostgREST: POST /rest/v1/rpc/<name>.
--
-- Errors are raised with SQLSTATE 'P0001' and a stable machine code as the message
-- (e.g. 'SLOT_FULL'). Clients map codes to copy; see docs/contract.md.

-- ---------------------------------------------------------------- helpers (not exposed)
create or replace function public._require_user() returns uuid
language plpgsql stable set search_path = '' as $$
declare uid uuid := auth.uid();
begin
  if uid is null then raise exception 'AUTH_REQUIRED' using errcode = 'P0001'; end if;
  return uid;
end $$;

create or replace function public._point(p_lat double precision, p_lng double precision)
returns extensions.geography
language plpgsql immutable set search_path = '' as $$
begin
  if p_lat is null or p_lng is null then return null; end if;
  if p_lat not between -90 and 90 or p_lng not between -180 and 180 then
    raise exception 'INVALID_LOCATION' using errcode = 'P0001';
  end if;
  return extensions.st_setsrid(extensions.st_makepoint(p_lng, p_lat), 4326)::extensions.geography;
end $$;

create or replace function public._notify(p_user uuid, p_kind text, p_slot uuid, p_payload jsonb default '{}')
returns void language sql security definer set search_path = '' as $$
  insert into public.notifications (user_id, kind, slot_id, payload) values (p_user, p_kind, p_slot, p_payload);
$$;

-- Recompute open/full after seat changes. Caller must hold the slot row lock.
create or replace function public._refresh_fill(p_slot uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare taken int; cap int; st public.slot_status;
begin
  select seats, status into cap, st from public.slots where id = p_slot;
  if st not in ('open', 'full') then return; end if;
  select count(*) into taken from public.applications where slot_id = p_slot and status = 'confirmed';
  update public.slots set status = case when taken >= cap then 'full' else 'open' end::public.slot_status
   where id = p_slot;
end $$;

-- Lowest free seat number for a slot, or null when full. Caller must hold the slot row lock.
create or replace function public._free_seat(p_slot uuid) returns smallint
language sql stable security definer set search_path = '' as $$
  select s.n::smallint
    from public.slots sl, generate_series(1, sl.seats) as s(n)
   where sl.id = p_slot
     and not exists (select 1 from public.applications a
                      where a.slot_id = p_slot and a.seat_no = s.n and a.status = 'confirmed')
   order by s.n limit 1;
$$;

-- Promote the first waitlisted person into a freed seat (instant-mode slots).
create or replace function public._promote_waitlist(p_slot uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare next_app public.applications; seat smallint;
begin
  seat := public._free_seat(p_slot);
  if seat is null then return; end if;
  select * into next_app from public.applications
   where slot_id = p_slot and status = 'waitlisted'
   order by waitlist_pos, created_at limit 1 for update;
  if not found then return; end if;
  update public.applications set status = 'confirmed', seat_no = seat, waitlist_pos = null
   where id = next_app.id;
  perform public._notify(next_app.applicant_id, 'waitlist_promoted', p_slot, jsonb_build_object('seat_no', seat));
end $$;

-- ---------------------------------------------------------------- explore (guests allowed)
create or replace function public.slots_nearby(
  p_lat         double precision default null,
  p_lng         double precision default null,
  p_scope       public.explore_scope default 'nearby',
  p_radius_km   integer default 5,
  p_city        text default null,
  p_from        timestamptz default now(),
  p_to          timestamptz default now() + interval '14 days',
  p_categories  public.slot_category[] default null,
  p_min_pay     integer default 0,
  p_limit       integer default 30,
  p_offset      integer default 0
)
returns table (
  id uuid, poster_id uuid, poster_name text, poster_is_business boolean, poster_verified boolean,
  title text, category public.slot_category, starts_at timestamptz, ends_at timestamptz,
  is_remote boolean, area_text text, city text, pay_per_person integer, seats smallint,
  seats_taken integer, booking_mode public.booking_mode, policy public.booking_policy,
  status public.slot_status, distance_m integer, boosted boolean
)
language plpgsql stable security definer set search_path = '' as $$
declare
  origin extensions.geography := public._point(p_lat, p_lng);
  radius_m double precision := least(greatest(coalesce(p_radius_km, 5), 1), 50) * 1000.0;
begin
  if p_scope = 'nearby' and origin is null then
    raise exception 'LOCATION_REQUIRED' using errcode = 'P0001';
  end if;
  return query
  select s.id, s.poster_id, p.display_name, p.is_business, p.id_verified,
         s.title, s.category, s.starts_at, s.ends_at, s.is_remote, s.area_text, s.city,
         s.pay_per_person, s.seats,
         (select count(*)::int from public.applications a where a.slot_id = s.id and a.status = 'confirmed'),
         s.booking_mode, s.policy, s.status,
         case when origin is not null and s.location is not null
              then extensions.st_distance(s.location, origin)::int end,
         coalesce(s.boosted_until > now(), false)
    from public.slots s
    join public.profiles p on p.id = s.poster_id
   where s.status in ('open', 'full')
     and s.starts_at >= coalesce(p_from, now())
     and s.starts_at <  coalesce(p_to, now() + interval '14 days')
     and (p_categories is null or s.category = any (p_categories))
     and s.pay_per_person >= coalesce(p_min_pay, 0)
     and case p_scope
           when 'remote' then s.is_remote
           when 'city'   then s.is_remote or p_city is null or lower(s.city) = lower(p_city)
           else s.is_remote or extensions.st_dwithin(s.location, origin, radius_m)
         end
   order by coalesce(s.boosted_until > now(), false) desc, s.starts_at,
            case when origin is not null and s.location is not null
                 then extensions.st_distance(s.location, origin) end nulls last
   limit least(greatest(coalesce(p_limit, 30), 1), 50)
  offset greatest(coalesce(p_offset, 0), 0);
end $$;

-- Full slot detail. Exact address, pin and report note only for the poster and confirmed people.
create or replace function public.slot_details(p_slot_id uuid) returns jsonb
language plpgsql stable security definer set search_path = '' as $$
declare s public.slots; uid uuid := auth.uid(); insider boolean; result jsonb;
begin
  select * into s from public.slots where id = p_slot_id;
  if not found or (s.status = 'draft' and s.poster_id is distinct from uid) then
    raise exception 'SLOT_NOT_FOUND' using errcode = 'P0001';
  end if;
  insider := uid is not null and (s.poster_id = uid or exists (
    select 1 from public.applications a
     where a.slot_id = s.id and a.applicant_id = uid and a.status in ('confirmed', 'completed')));
  result := jsonb_build_object(
    'id', s.id, 'poster_id', s.poster_id, 'title', s.title, 'description', s.description,
    'category', s.category, 'starts_at', s.starts_at, 'ends_at', s.ends_at,
    'is_remote', s.is_remote, 'area_text', s.area_text, 'city', s.city,
    'pay_per_person', s.pay_per_person, 'seats', s.seats,
    'seats_taken', (select count(*) from public.applications a where a.slot_id = s.id and a.status = 'confirmed'),
    'booking_mode', s.booking_mode, 'policy', s.policy, 'status', s.status,
    'my_application', (select to_jsonb(a) - 'note' from public.applications a
                        where a.slot_id = s.id and a.applicant_id = uid),
    'is_mine', s.poster_id is not distinct from uid,
    'poster', (select jsonb_build_object('id', p.id, 'display_name', p.display_name,
                       'is_business', p.is_business, 'id_verified', p.id_verified, 'avatar_path', p.avatar_path)
                 from public.profiles p where p.id = s.poster_id)
  );
  if insider then
    result := result || jsonb_build_object(
      'address_text', s.address_text, 'report_note', s.report_note,
      'lat', extensions.st_y(s.location::extensions.geometry),
      'lng', extensions.st_x(s.location::extensions.geometry));
  end if;
  return result;
end $$;

-- ---------------------------------------------------------------- posting
create or replace function public.create_slot(
  p_title text, p_category public.slot_category, p_starts_at timestamptz, p_ends_at timestamptz,
  p_pay_per_person integer, p_seats integer,
  p_is_remote boolean default false, p_lat double precision default null, p_lng double precision default null,
  p_address_text text default null, p_area_text text default null, p_city text default null,
  p_description text default null, p_report_note text default null,
  p_booking_mode public.booking_mode default 'instant',
  p_policy public.booking_policy default 'anyone_verified',
  p_publish boolean default true
) returns public.slots
language plpgsql security definer set search_path = '' as $$
declare uid uuid := public._require_user(); row public.slots;
begin
  if p_starts_at <= now() + interval '30 minutes' then
    raise exception 'SLOT_STARTS_TOO_SOON' using errcode = 'P0001';
  end if;
  if not p_is_remote and (p_lat is null or p_lng is null) then
    raise exception 'LOCATION_REQUIRED' using errcode = 'P0001';
  end if;
  insert into public.slots (poster_id, title, description, category, starts_at, ends_at, is_remote,
                            location, address_text, area_text, city, report_note, pay_per_person,
                            seats, booking_mode, policy, status)
  values (uid, btrim(p_title), p_description, p_category, p_starts_at, p_ends_at, coalesce(p_is_remote, false),
          case when p_is_remote then null else public._point(p_lat, p_lng) end,
          p_address_text, p_area_text, p_city, p_report_note, p_pay_per_person,
          p_seats, p_booking_mode, p_policy,
          case when p_publish then 'open' else 'draft' end::public.slot_status)
  returning * into row;
  return row;
end $$;

create or replace function public.cancel_slot(p_slot_id uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare uid uuid := public._require_user(); s public.slots; a record;
begin
  select * into s from public.slots where id = p_slot_id for update;
  if not found or s.poster_id <> uid then raise exception 'SLOT_NOT_FOUND' using errcode = 'P0001'; end if;
  if s.status in ('completed', 'cancelled') then raise exception 'SLOT_CLOSED' using errcode = 'P0001'; end if;
  update public.slots set status = 'cancelled' where id = s.id;
  for a in select id, applicant_id from public.applications
            where slot_id = s.id and status in ('applied', 'confirmed', 'waitlisted') loop
    update public.applications set status = 'declined', seat_no = null, waitlist_pos = null where id = a.id;
    perform public._notify(a.applicant_id, 'slot_cancelled', s.id);
  end loop;
end $$;

-- ---------------------------------------------------------------- booking / applying
-- Instant-mode slots: confirm into a seat, or waitlist when full.
-- Approve-mode slots: record an application for the poster to confirm.
create or replace function public.book_slot(p_slot_id uuid, p_note text default null)
returns public.applications
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_user();
  me public.profiles;
  s public.slots;
  existing public.applications;
  seat smallint;
  next_status public.application_status;
  wl_pos integer;
  result public.applications;
begin
  select * into me from public.profiles where id = uid;
  if me.is_business then raise exception 'BUSINESS_CANNOT_APPLY' using errcode = 'P0001'; end if;

  select * into s from public.slots where id = p_slot_id for update;
  if not found or s.status = 'draft' then raise exception 'SLOT_NOT_FOUND' using errcode = 'P0001'; end if;
  if s.poster_id = uid then raise exception 'OWN_SLOT' using errcode = 'P0001'; end if;
  if s.status not in ('open', 'full') or s.starts_at <= now() then
    raise exception 'SLOT_CLOSED' using errcode = 'P0001';
  end if;

  -- Booking policy
  if s.policy = 'women_only' and not exists (
       select 1 from public.profile_private pp where pp.user_id = uid and pp.gender = 'female') then
    raise exception 'POLICY_WOMEN_ONLY' using errcode = 'P0001';
  elsif s.policy = 'saved_only' and not exists (
       select 1 from public.saved_workers sw where sw.poster_id = s.poster_id and sw.worker_id = uid) then
    raise exception 'POLICY_SAVED_ONLY' using errcode = 'P0001';
  elsif s.policy = 'anyone_verified' and not exists (
       select 1 from auth.users u where u.id = uid
          and (u.phone_confirmed_at is not null or u.email_confirmed_at is not null)) then
    raise exception 'POLICY_VERIFIED_ONLY' using errcode = 'P0001';
  end if;

  select * into existing from public.applications where slot_id = s.id and applicant_id = uid for update;
  if found and existing.status in ('applied', 'confirmed', 'waitlisted', 'completed') then
    raise exception 'ALREADY_APPLIED' using errcode = 'P0001';
  end if;
  if found and existing.status in ('declined', 'late_cancel', 'no_show') then
    raise exception 'CANNOT_REAPPLY' using errcode = 'P0001';
  end if;

  if s.booking_mode = 'approve' then
    next_status := 'applied';
  else
    seat := public._free_seat(s.id);
    if seat is not null then
      next_status := 'confirmed';
    else
      next_status := 'waitlisted';
      select coalesce(max(waitlist_pos), 0) + 1 into wl_pos from public.applications where slot_id = s.id;
    end if;
  end if;

  insert into public.applications (slot_id, applicant_id, status, seat_no, waitlist_pos, note)
  values (s.id, uid, next_status, seat, wl_pos, left(p_note, 300))
  on conflict (slot_id, applicant_id) do update
     set status = excluded.status, seat_no = excluded.seat_no,
         waitlist_pos = excluded.waitlist_pos, note = excluded.note
  returning * into result;

  perform public._refresh_fill(s.id);
  if next_status = 'confirmed' then
    perform public._notify(uid, 'booking_confirmed', s.id, jsonb_build_object('seat_no', seat));
  end if;
  perform public._notify(s.poster_id, 'application_received', s.id,
                         jsonb_build_object('application_id', result.id, 'status', next_status));
  return result;
end $$;

-- Applicant cancels. Inside the 18-hour window a confirmed seat becomes a late cancel.
create or replace function public.withdraw_application(p_application_id uuid)
returns public.applications
language plpgsql security definer set search_path = '' as $$
declare uid uuid := public._require_user(); a public.applications; s public.slots; result public.applications;
begin
  select * into a from public.applications where id = p_application_id;
  if not found or a.applicant_id <> uid then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  select * into s from public.slots where id = a.slot_id for update;
  if a.status not in ('applied', 'confirmed', 'waitlisted') or s.starts_at <= now() then
    raise exception 'CANNOT_WITHDRAW' using errcode = 'P0001';
  end if;
  update public.applications
     set status = case when a.status = 'confirmed' and s.starts_at - now() < interval '18 hours'
                       then 'late_cancel' else 'withdrawn' end::public.application_status,
         seat_no = null, waitlist_pos = null
   where id = a.id returning * into result;
  if a.status = 'confirmed' and s.booking_mode = 'instant' then perform public._promote_waitlist(s.id); end if;
  perform public._refresh_fill(s.id);
  return result;
end $$;

-- ---------------------------------------------------------------- poster actions
create or replace function public.confirm_applicant(p_application_id uuid)
returns public.applications
language plpgsql security definer set search_path = '' as $$
declare uid uuid := public._require_user(); a public.applications; s public.slots; seat smallint; result public.applications;
begin
  select * into a from public.applications where id = p_application_id;
  if not found then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  select * into s from public.slots where id = a.slot_id for update;
  if s.poster_id <> uid then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  if s.status not in ('open', 'full', 'locked') or s.starts_at <= now() then
    raise exception 'SLOT_CLOSED' using errcode = 'P0001';
  end if;
  if a.status not in ('applied', 'waitlisted') then raise exception 'INVALID_STATE' using errcode = 'P0001'; end if;
  seat := public._free_seat(s.id);
  if seat is null then raise exception 'SLOT_FULL' using errcode = 'P0001'; end if;
  update public.applications set status = 'confirmed', seat_no = seat, waitlist_pos = null
   where id = a.id returning * into result;
  perform public._refresh_fill(s.id);
  perform public._notify(a.applicant_id, 'application_confirmed', s.id, jsonb_build_object('seat_no', seat));
  return result;
end $$;

create or replace function public.decline_applicant(p_application_id uuid)
returns public.applications
language plpgsql security definer set search_path = '' as $$
declare uid uuid := public._require_user(); a public.applications; s public.slots; result public.applications;
begin
  select * into a from public.applications where id = p_application_id;
  if not found then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  select * into s from public.slots where id = a.slot_id for update;
  if s.poster_id <> uid then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  if a.status not in ('applied', 'waitlisted', 'confirmed') or s.starts_at <= now() then
    raise exception 'INVALID_STATE' using errcode = 'P0001';
  end if;
  update public.applications set status = 'declined', seat_no = null, waitlist_pos = null
   where id = a.id returning * into result;
  if a.status = 'confirmed' and s.booking_mode = 'instant' then perform public._promote_waitlist(s.id); end if;
  perform public._refresh_fill(s.id);
  perform public._notify(a.applicant_id, 'application_declined', s.id);
  return result;
end $$;

-- After the slot starts: mark each confirmed person as completed (with how they were paid) or no-show.
create or replace function public.mark_attendance(
  p_application_id uuid, p_attended boolean, p_payment public.payment_status default 'unpaid'
) returns public.applications
language plpgsql security definer set search_path = '' as $$
declare uid uuid := public._require_user(); a public.applications; s public.slots; result public.applications;
begin
  select * into a from public.applications where id = p_application_id;
  if not found then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  select * into s from public.slots where id = a.slot_id for update;
  if s.poster_id <> uid then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  if s.starts_at > now() then raise exception 'SLOT_NOT_STARTED' using errcode = 'P0001'; end if;
  if a.status not in ('confirmed', 'completed', 'no_show') then raise exception 'INVALID_STATE' using errcode = 'P0001'; end if;
  if now() > s.ends_at + interval '7 days' and a.status <> 'confirmed' then
    raise exception 'ATTENDANCE_LOCKED' using errcode = 'P0001';
  end if;
  update public.applications
     set status = case when p_attended then 'completed' else 'no_show' end::public.application_status,
         payment_status = case when p_attended then coalesce(p_payment, 'unpaid') else 'unpaid' end::public.payment_status,
         completed_at = case when p_attended then now() end
   where id = a.id returning * into result;
  if p_attended then perform public._notify(a.applicant_id, 'slot_completed', s.id); end if;
  if not exists (select 1 from public.applications where slot_id = s.id and status = 'confirmed') then
    update public.slots set status = 'completed' where id = s.id;
  end if;
  return result;
end $$;

-- ---------------------------------------------------------------- reviews
create or replace function public.leave_review(p_slot_id uuid, p_subject_id uuid, p_rating integer, p_body text default null)
returns public.reviews
language plpgsql security definer set search_path = '' as $$
declare uid uuid := public._require_user(); s public.slots; ok boolean; result public.reviews;
begin
  select * into s from public.slots where id = p_slot_id;
  if not found then raise exception 'SLOT_NOT_FOUND' using errcode = 'P0001'; end if;
  ok := (s.poster_id = uid and exists (select 1 from public.applications
            where slot_id = s.id and applicant_id = p_subject_id and status = 'completed'))
     or (s.poster_id = p_subject_id and exists (select 1 from public.applications
            where slot_id = s.id and applicant_id = uid and status = 'completed'));
  if not ok then raise exception 'REVIEW_NOT_ALLOWED' using errcode = 'P0001'; end if;
  insert into public.reviews (slot_id, author_id, subject_id, rating, body)
  values (s.id, uid, p_subject_id, p_rating, left(p_body, 600))
  on conflict (slot_id, author_id, subject_id) do update set rating = excluded.rating, body = excluded.body
  returning * into result;
  perform public._notify(p_subject_id, 'review_received', s.id, jsonb_build_object('rating', p_rating));
  return result;
end $$;

-- ---------------------------------------------------------------- profile numbers (public aggregates only)
create or replace function public.profile_stats(p_user_id uuid)
returns table (slots_done integer, no_shows integer, late_cancels integer, show_up_rate numeric,
               rating_avg numeric, rating_count integer, slots_posted integer)
language sql stable security definer set search_path = '' as $$
  with a as (
    select count(*) filter (where status = 'completed')::int as done,
           count(*) filter (where status = 'no_show')::int as noshow,
           count(*) filter (where status = 'late_cancel')::int as late
      from public.applications where applicant_id = p_user_id
  )
  select a.done, a.noshow, a.late,
         case when a.done + a.noshow + a.late = 0 then null
              else round(100.0 * a.done / (a.done + a.noshow + a.late), 0) end,
         (select round(avg(rating)::numeric, 1) from public.reviews where subject_id = p_user_id),
         (select count(*)::int from public.reviews where subject_id = p_user_id),
         (select count(*)::int from public.slots where poster_id = p_user_id and status <> 'draft')
    from a;
$$;

-- Caller's own money summary for a period (pay is settled off-platform; this is a record).
create or replace function public.my_earnings(p_from timestamptz, p_to timestamptz)
returns table (earned integer, earned_slots integer, awaiting integer, paid_out integer, expected integer)
language sql stable security definer set search_path = '' as $$
  select
    coalesce(sum(s.pay_per_person) filter (where a.applicant_id = auth.uid() and a.status = 'completed'
                                            and a.payment_status <> 'unpaid'), 0)::int,
    count(*) filter (where a.applicant_id = auth.uid() and a.status = 'completed')::int,
    coalesce(sum(s.pay_per_person) filter (where a.applicant_id = auth.uid() and a.status = 'completed'
                                            and a.payment_status = 'unpaid'), 0)::int,
    coalesce(sum(s.pay_per_person) filter (where s.poster_id = auth.uid() and a.status = 'completed'
                                            and a.payment_status <> 'unpaid'), 0)::int,
    coalesce(sum(s.pay_per_person) filter (where a.applicant_id = auth.uid() and a.status = 'confirmed'), 0)::int
  from public.applications a
  join public.slots s on s.id = a.slot_id
  where (a.applicant_id = auth.uid() or s.poster_id = auth.uid())
    and s.starts_at >= p_from and s.starts_at < p_to;
$$;

-- What My slots needs to decide whether to show the Applied <-> Posted toggle.
create or replace function public.my_slot_counts()
returns table (applied_upcoming integer, posted_upcoming integer, new_applicants integer, is_business boolean)
language sql stable security definer set search_path = '' as $$
  select
    (select count(*)::int from public.applications a join public.slots s on s.id = a.slot_id
      where a.applicant_id = auth.uid() and a.status in ('applied', 'confirmed', 'waitlisted') and s.ends_at > now()),
    (select count(*)::int from public.slots where poster_id = auth.uid() and status in ('draft', 'open', 'full', 'locked') and ends_at > now()),
    (select count(*)::int from public.applications a join public.slots s on s.id = a.slot_id
      where s.poster_id = auth.uid() and a.status = 'applied' and s.ends_at > now()),
    (select is_business from public.profiles where id = auth.uid());
$$;

-- ---------------------------------------------------------------- scheduled housekeeping
-- Lock lineups 2 hours before start (no new bookings; poster can still swap people).
create or replace function public.lock_due_slots() returns integer
language sql security definer set search_path = '' as $$
  with u as (
    update public.slots set status = 'locked'
     where status in ('open', 'full') and starts_at <= now() + interval '2 hours'
    returning 1
  ) select count(*)::int from u;
$$;

-- Queue reminder notifications ~18h before start for confirmed people (once).
create or replace function public.queue_reminders() returns integer
language sql security definer set search_path = '' as $$
  with due as (
    select a.applicant_id, a.slot_id from public.applications a join public.slots s on s.id = a.slot_id
     where a.status = 'confirmed'
       and s.starts_at between now() + interval '17 hours' and now() + interval '18 hours'
       and not exists (select 1 from public.notifications n
                        where n.user_id = a.applicant_id and n.slot_id = a.slot_id and n.kind = 'slot_reminder')
  ), ins as (
    insert into public.notifications (user_id, kind, slot_id) select applicant_id, 'slot_reminder', slot_id from due
    returning 1
  ) select count(*)::int from ins;
$$;

-- ---------------------------------------------------------------- privileges on functions
revoke execute on all functions in schema public from public, anon, authenticated;

grant execute on function public.slots_nearby(double precision, double precision, public.explore_scope, integer, text,
                                              timestamptz, timestamptz, public.slot_category[], integer, integer, integer)
  to anon, authenticated;
grant execute on function public.slot_details(uuid) to anon, authenticated;
grant execute on function public.profile_stats(uuid) to anon, authenticated;

-- Write functions are also executable by anon so a guest gets AUTH_REQUIRED (the sign-in gate)
-- instead of a bare permission error; each one calls _require_user() before doing anything.
grant execute on function public.create_slot(text, public.slot_category, timestamptz, timestamptz, integer, integer,
                                             boolean, double precision, double precision, text, text, text, text, text,
                                             public.booking_mode, public.booking_policy, boolean) to anon, authenticated;
grant execute on function public.cancel_slot(uuid) to anon, authenticated;
grant execute on function public.book_slot(uuid, text) to anon, authenticated;
grant execute on function public.withdraw_application(uuid) to anon, authenticated;
grant execute on function public.confirm_applicant(uuid) to anon, authenticated;
grant execute on function public.decline_applicant(uuid) to anon, authenticated;
grant execute on function public.mark_attendance(uuid, boolean, public.payment_status) to anon, authenticated;
grant execute on function public.leave_review(uuid, uuid, integer, text) to anon, authenticated;
grant execute on function public.my_earnings(timestamptz, timestamptz) to anon, authenticated;
grant execute on function public.my_slot_counts() to anon, authenticated;
-- touch_updated_at / handle_new_user run as triggers; lock_due_slots / queue_reminders run from pg_cron.

-- ---------------------------------------------------------------- cron (hosted Supabase ships pg_cron)
create extension if not exists pg_cron;
select cron.schedule('sparebirds-lock-due-slots', '*/10 * * * *', $$select public.lock_due_slots()$$);
select cron.schedule('sparebirds-queue-reminders', '*/15 * * * *', $$select public.queue_reminders()$$);
