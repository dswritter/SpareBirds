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
