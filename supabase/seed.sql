-- Development seed: the sample people, businesses and slots from the mockups (all synthetic).
-- Runs on `supabase db reset`. Never run against production.
-- Every seeded account uses a +91 99999 0000x test number; configure them as test OTPs in Auth.

insert into auth.users (id, instance_id, aud, role, phone, phone_confirmed_at, raw_user_meta_data, created_at, updated_at)
values
  ('00000000-0000-4000-a000-000000000001', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900001', now(), '{"display_name":"Pooja N."}', now(), now()),
  ('00000000-0000-4000-a000-000000000002', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900002', now(), '{"display_name":"Rohan K."}', now(), now()),
  ('00000000-0000-4000-a000-000000000003', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900003', now(), '{"display_name":"Ayesha M."}', now(), now()),
  ('00000000-0000-4000-a000-000000000004', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900004', now(), '{"display_name":"Vikram S."}', now(), now()),
  ('00000000-0000-4000-a000-000000000005', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900005', now(), '{"display_name":"Meera I."}', now(), now()),
  ('00000000-0000-4000-a000-0000000000b1', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900011', now(), '{"is_business":true,"business_name":"Brew & Bun Café"}', now(), now()),
  ('00000000-0000-4000-a000-0000000000b2', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900012', now(), '{"is_business":true,"business_name":"Shubh Events"}', now(), now()),
  ('00000000-0000-4000-a000-0000000000b3', '00000000-0000-0000-0000-000000000000', 'authenticated', 'authenticated', '919999900013', now(), '{"is_business":true,"business_name":"Tiffinly"}', now(), now());

update public.profiles set home_area = 'Koramangala', city = 'Bengaluru' where true;
update public.profiles set id_verified = true where id in (
  '00000000-0000-4000-a000-000000000001', '00000000-0000-4000-a000-000000000002',
  '00000000-0000-4000-a000-000000000003', '00000000-0000-4000-a000-0000000000b1',
  '00000000-0000-4000-a000-0000000000b2', '00000000-0000-4000-a000-0000000000b3');
update public.profile_private set gender = 'female' where user_id in (
  '00000000-0000-4000-a000-000000000001', '00000000-0000-4000-a000-000000000003', '00000000-0000-4000-a000-000000000005');

-- Slots: next Saturday/Sunday relative to today, times in IST.
with d as (
  -- the coming Saturday that is at least a day away
  select (date_trunc('week', (now() at time zone 'Asia/Kolkata') + interval '2 days') + interval '5 days')::timestamp as sat
)
insert into public.slots (id, poster_id, title, description, category, starts_at, ends_at, is_remote, location,
                          address_text, area_text, city, report_note, pay_per_person, seats, booking_mode, policy)
select * from (values
  ('10000000-0000-4000-a000-000000000001'::uuid, '00000000-0000-4000-a000-0000000000b1'::uuid,
   'Pamphlet distribution for a new café launch', 'Hand out 400 flyers near the signal and the bus stop. T-shirt provided.',
   'promo'::public.slot_category, ((select sat from d) + interval '10 hours') at time zone 'Asia/Kolkata', ((select sat from d) + interval '14 hours') at time zone 'Asia/Kolkata',
   false, public._point(12.9345, 77.6113), 'Forum Mall signal, Hosur Road', 'Koramangala', 'Bengaluru', 'Café counter, 9:45 AM. Ask for Arjun.',
   600, 5::smallint, 'instant'::public.booking_mode, 'anyone_verified'::public.booking_policy),
  ('10000000-0000-4000-a000-000000000002', '00000000-0000-4000-a000-0000000000b2',
   'Guest registration desk, wedding reception', 'Greet guests, check names on the list, guide them to seating.',
   'events', ((select sat from d) + interval '16 hours') at time zone 'Asia/Kolkata', ((select sat from d) + interval '22 hours') at time zone 'Asia/Kolkata',
   false, public._point(12.9116, 77.6474), 'Sri Sai Convention Hall, 27th Main', 'HSR Layout', 'Bengaluru', 'Gate 2, 3:30 PM.',
   1200, 4, 'approve', 'anyone_verified'),
  ('10000000-0000-4000-a000-000000000003', '00000000-0000-4000-a000-0000000000b3',
   'Test a food-delivery app checkout on Android', 'Follow a 20-step script and record what breaks. Android 12+ phone needed.',
   'remote', ((select sat from d) + interval '19 hours') at time zone 'Asia/Kolkata', ((select sat from d) + interval '22 hours') at time zone 'Asia/Kolkata',
   true, null, null, null, null, 'Join the call link sent after confirmation.',
   900, 3, 'approve', 'anyone_verified'),
  ('10000000-0000-4000-a000-000000000004', '00000000-0000-4000-a000-000000000005',
   'Maths tutor for my son, Class 8 (trial session)', 'Algebra basics. Trial session first; weekly if it goes well.',
   'tuition', ((select sat from d) + interval '17 hours') at time zone 'Asia/Kolkata', ((select sat from d) + interval '19 hours') at time zone 'Asia/Kolkata',
   false, public._point(12.9279, 77.6271), 'Shared after confirmation', 'Jakkasandra', 'Bengaluru', 'Ring the bell at flat 3B.',
   500, 1, 'approve', 'women_only'),
  ('10000000-0000-4000-a000-000000000005', '00000000-0000-4000-a000-000000000001',
   'Help me run a stall at the Sunday flea market', 'Set up, sell handmade candles, pack up. Lunch included.',
   'events', ((select sat from d) + interval '1 day 8 hours') at time zone 'Asia/Kolkata', ((select sat from d) + interval '1 day 13 hours') at time zone 'Asia/Kolkata',
   false, public._point(12.9338, 77.6046), 'Jyoti Nivas College grounds', 'Koramangala', 'Bengaluru', 'Stall 14 near the main gate.',
   750, 3, 'approve', 'anyone_verified')
) v;

insert into public.saved_workers (poster_id, worker_id) values
  ('00000000-0000-4000-a000-0000000000b2', '00000000-0000-4000-a000-000000000002'),
  ('00000000-0000-4000-a000-0000000000b2', '00000000-0000-4000-a000-000000000003');

insert into public.community_posts (author_id, kind, title, body, linked_slot_id, city, area_text) values
  ('00000000-0000-4000-a000-000000000002', 'story', 'I paid my whole semester fee with 14 weekends of event gigs',
   'Started with one wedding registration desk in July. Turn up 15 minutes early, every time.', null, 'Bengaluru', 'Koramangala'),
  ('00000000-0000-4000-a000-0000000000b2', 'shoutout', 'Thank you to the 6 people who saved our Saturday reception',
   'Our regular crew cancelled at 4 PM. We posted at 4:20 and had a full team by 5.', '10000000-0000-4000-a000-000000000002', 'Bengaluru', 'HSR Layout'),
  ('00000000-0000-4000-a000-000000000003', 'question', 'First time posting a tuition slot. What''s a fair rate for Class 10 science?',
   null, null, 'Bengaluru', 'Koramangala');
