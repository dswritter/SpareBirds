\set ON_ERROR_STOP 0
\pset pager off
-- helpers
create or replace function pg_temp.as_user(u text) returns void language plpgsql as $$
begin
  if u is null then
    perform set_config('request.jwt.claim.sub', '', false);
    execute 'set role anon';
  else
    perform set_config('request.jwt.claim.sub', u, false);
    execute 'set role authenticated';
  end if;
end $$;

\echo '== 1 guest explore near Koramangala (expect 5 rows incl. remote)'
select pg_temp.as_user(null);
select title, category, distance_m, seats_taken, poster_is_business from public.slots_nearby(12.9352, 77.6245, 'nearby', 5) ;

\echo '== 2 guest cannot read exact location (expect permission denied)'
select location from public.slots limit 1;

\echo '== 3 guest slot_details hides address (expect address null)'
select d->>'title' as title, d->>'address_text' as address from public.slot_details('10000000-0000-4000-a000-000000000001') d;

\echo '== 4 guest book -> AUTH_REQUIRED'
select public.book_slot('10000000-0000-4000-a000-000000000001');
reset role;

\echo '== 5 business cannot apply -> BUSINESS_CANNOT_APPLY'
select pg_temp.as_user('00000000-0000-4000-a000-0000000000b2');
select public.book_slot('10000000-0000-4000-a000-000000000001');
reset role;

\echo '== 6 Rohan (not female) on women-only tuition -> POLICY_WOMEN_ONLY'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
select public.book_slot('10000000-0000-4000-a000-000000000004');
reset role;

\echo '== 7 instant booking fills 5 seats then waitlists'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002'); select status, seat_no from public.book_slot('10000000-0000-4000-a000-000000000001'); reset role;
select pg_temp.as_user('00000000-0000-4000-a000-000000000003'); select status, seat_no from public.book_slot('10000000-0000-4000-a000-000000000001'); reset role;
select pg_temp.as_user('00000000-0000-4000-a000-000000000004'); select status, seat_no from public.book_slot('10000000-0000-4000-a000-000000000001'); reset role;
select pg_temp.as_user('00000000-0000-4000-a000-000000000005'); select status, seat_no from public.book_slot('10000000-0000-4000-a000-000000000001'); reset role;
select pg_temp.as_user('00000000-0000-4000-a000-000000000001'); select status, seat_no from public.book_slot('10000000-0000-4000-a000-000000000001'); reset role;
select status from public.slots where id = '10000000-0000-4000-a000-000000000001';
-- a sixth person (new user) gets waitlisted
insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at)
values ('00000000-0000-4000-a000-000000000009', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900009', now(), '{"display_name":"Tenzin D."}', now(), now());
select pg_temp.as_user('00000000-0000-4000-a000-000000000009'); select status, waitlist_pos from public.book_slot('10000000-0000-4000-a000-000000000001'); reset role;

\echo '== 8 double booking -> ALREADY_APPLIED'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002'); select public.book_slot('10000000-0000-4000-a000-000000000001'); reset role;

\echo '== 9 Ayesha withdraws (slot is days away -> withdrawn); Tenzin promoted into seat 2'
select pg_temp.as_user('00000000-0000-4000-a000-000000000003');
select status from public.withdraw_application((select id from public.applications where applicant_id = '00000000-0000-4000-a000-000000000003' and slot_id = '10000000-0000-4000-a000-000000000001'));
reset role;
select p.display_name, a.status, a.seat_no from public.applications a join public.profiles p on p.id = a.applicant_id
 where slot_id = '10000000-0000-4000-a000-000000000001' order by seat_no nulls last;

\echo '== 10 RLS: Rohan sees only his own application on that slot (expect 1); poster Brew&Bun sees all (expect 6)'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002'); select count(*) from public.applications where slot_id = '10000000-0000-4000-a000-000000000001'; reset role;
select pg_temp.as_user('00000000-0000-4000-a000-0000000000b1'); select count(*) from public.applications where slot_id = '10000000-0000-4000-a000-000000000001'; reset role;

\echo '== 11 confirmed person gets the address via slot_details'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
select d->>'address_text' as address, d->'my_application'->>'status' as mine from public.slot_details('10000000-0000-4000-a000-000000000001') d;
reset role;

\echo '== 12 user cannot flip is_business or id_verified (expect permission denied x2)'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
update public.profiles set is_business = true where id = '00000000-0000-4000-a000-000000000002';
update public.profiles set id_verified = true where id = '00000000-0000-4000-a000-000000000002';
\echo '   ...but can edit bio (expect UPDATE 1)'
update public.profiles set bio = 'Weekend event crew' where id = '00000000-0000-4000-a000-000000000002';
\echo '   ...and cannot edit someone else (expect UPDATE 0)'
update public.profiles set bio = 'hacked' where id = '00000000-0000-4000-a000-000000000003';
\echo '   ...and cannot write applications directly (expect permission denied)'
insert into public.applications (slot_id, applicant_id, status) values ('10000000-0000-4000-a000-000000000002', '00000000-0000-4000-a000-000000000002', 'confirmed');
reset role;

\echo '== 13 approve-mode: Rohan applies to wedding desk, poster confirms'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002'); select status from public.book_slot('10000000-0000-4000-a000-000000000002', 'Did 30 events'); reset role;
select pg_temp.as_user('00000000-0000-4000-a000-000000000001');
\echo '   non-poster confirm -> APPLICATION_NOT_FOUND'
select public.confirm_applicant((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000002' limit 1));
reset role;
select pg_temp.as_user('00000000-0000-4000-a000-0000000000b2');
select status, seat_no from public.confirm_applicant((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000002' limit 1));
reset role;

\echo '== 14 Pooja posts AND applied -> toggle counts'
select pg_temp.as_user('00000000-0000-4000-a000-000000000001'); select * from public.my_slot_counts(); reset role;
select pg_temp.as_user('00000000-0000-4000-a000-0000000000b1'); select * from public.my_slot_counts(); reset role;

\echo '== 15 create_slot (remote) by a person, and too-soon rejected'
select pg_temp.as_user('00000000-0000-4000-a000-000000000003');
select title, status, is_remote from public.create_slot('Proofread my college magazine, 12 pages', 'remote', now() + interval '3 days', now() + interval '3 days 2 hours', 400, 1, true);
select public.create_slot('Too soon', 'promo', now() + interval '5 minutes', now() + interval '2 hours', 400, 1, true);
\echo '   on-ground without location -> LOCATION_REQUIRED'
select public.create_slot('Need a helper', 'promo', now() + interval '3 days', now() + interval '3 days 2 hours', 400, 1, false);
reset role;

\echo '== 16 notifications created (expect several kinds)'
select kind, count(*) from public.notifications group by kind order by kind;

\echo '== 17 attendance + stats + earnings (simulate slot in the past)'
update public.slots set starts_at = now() - interval '5 hours', ends_at = now() - interval '1 hour', status = 'locked'
 where id = '10000000-0000-4000-a000-000000000001';
select pg_temp.as_user('00000000-0000-4000-a000-0000000000b1');
select status, payment_status from public.mark_attendance((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000001' and applicant_id = '00000000-0000-4000-a000-000000000002'), true, 'paid_upi');
select status from public.mark_attendance((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000001' and applicant_id = '00000000-0000-4000-a000-000000000004'), false);
reset role;
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
select * from public.my_earnings(now() - interval '30 days', now() + interval '30 days');
select rating_count from public.leave_review('10000000-0000-4000-a000-000000000001', '00000000-0000-4000-a000-0000000000b1', 5, 'Paid on time') r, lateral (select 1 as rating_count) x;
reset role;
select * from public.profile_stats('00000000-0000-4000-a000-000000000004');
select * from public.profile_stats('00000000-0000-4000-a000-0000000000b1');

\echo '== 18 cron helpers run'
select public.lock_due_slots() as locked, public.queue_reminders() as reminders;

\echo '== 19 email trigger: silent without vault secrets, posts with them (expect 0 then 1, and a failing hook never blocks)'
select count(*) as calls_before_config from net.calls;
insert into public.notifications (user_id, kind, payload) values ('00000000-0000-4000-a000-000000000002', 'slot_reminder', '{}');
select count(*) as calls_still_zero from net.calls;
insert into vault.decrypted_secrets values ('notify_function_url', 'https://example.supabase.co/functions/v1/notify-email'), ('notify_webhook_secret', 's3cret');
insert into public.notifications (user_id, kind, payload) values ('00000000-0000-4000-a000-000000000002', 'slot_reminder', '{}');
select count(*) as calls_now_one, bool_and(headers ? 'x-webhook-secret') as has_secret_header, bool_and(body->>'table' = 'notifications') as body_ok from net.calls;
\echo '   anon/authenticated cannot call the trigger function (expect permission denied)'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
select public._email_on_notification();
reset role;

\echo '== 20 messages: only the two parties can read/send, unread counts, closed threads'
-- applicant 002 messages the poster b1 about slot 1 (their application exists from section 5+)
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
select body from public.send_message((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000001' and applicant_id = '00000000-0000-4000-a000-000000000002'), '  Hi, can I bring a friend?  ');
select count(*) as applicant_sees from public.messages;
select unread from public.my_threads() where slot_id = '10000000-0000-4000-a000-000000000001';
reset role;
select pg_temp.as_user('00000000-0000-4000-a000-0000000000b1');
select count(*) as poster_sees from public.messages;
select unread, last_body from public.my_threads() where slot_id = '10000000-0000-4000-a000-000000000001' and other_id = '00000000-0000-4000-a000-000000000002';
select public.mark_thread_read((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000001' and applicant_id = '00000000-0000-4000-a000-000000000002'));
select unread from public.my_threads() where slot_id = '10000000-0000-4000-a000-000000000001' and other_id = '00000000-0000-4000-a000-000000000002';
select body from public.send_message((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000001' and applicant_id = '00000000-0000-4000-a000-000000000002'), 'Sure, one friend is fine.');
reset role;
\echo '   a stranger sees nothing and cannot send (expect 0, then APPLICATION_NOT_FOUND)'
select pg_temp.as_user('00000000-0000-4000-a000-000000000003');
select count(*) as stranger_sees from public.messages;
select public.send_message((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000001' and applicant_id = '00000000-0000-4000-a000-000000000002'), 'hello');
reset role;
\echo '   empty / too long / guest (expect MESSAGE_EMPTY, MESSAGE_TOO_LONG, AUTH_REQUIRED)'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
select public.send_message((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000001' and applicant_id = '00000000-0000-4000-a000-000000000002'), '   ');
select public.send_message((select id from public.applications where slot_id = '10000000-0000-4000-a000-000000000001' and applicant_id = '00000000-0000-4000-a000-000000000002'), repeat('x', 1001));
reset role;
select pg_temp.as_user(null);
select public.send_message('00000000-0000-4000-a000-0000000000ff', 'hi');
reset role;
\echo '   direct writes are blocked (expect permission denied)'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
insert into public.messages (application_id, sender_id, body) values ((select id from public.applications limit 1), '00000000-0000-4000-a000-000000000002', 'sneaky');
reset role;

\echo '== explore without remote (expect no is_remote rows)'
select pg_temp.as_user(null);
select count(*) filter (where is_remote) as remote_rows, count(*) > 0 as has_local
  from public.slots_nearby(12.9352, 77.6245, 'nearby', 5, p_include_remote => false);
\echo '== explore remote included by default (expect remote_rows > 0)'
select count(*) filter (where is_remote) as remote_rows from public.slots_nearby(12.9352, 77.6245, 'nearby', 5);
reset role;
\echo '== owner can mark preferences onboarded (expect 1 row, t)'
select pg_temp.as_user('00000000-0000-4000-a000-000000000002');
update public.preferences set onboarded_at = now(), include_remote = false, city = 'Pune' returning onboarded_at is not null;
reset role;
