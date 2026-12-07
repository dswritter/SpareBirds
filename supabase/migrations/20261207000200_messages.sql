-- Messages: a private thread between a slot's poster and each person who applied or booked.
-- One thread per application. Clients read through RLS; sending and read-marking go through functions.

create table public.messages (
  id              uuid primary key default gen_random_uuid(),
  application_id  uuid not null references public.applications (id) on delete cascade,
  sender_id       uuid not null references public.profiles (id) on delete cascade,
  body            text not null check (char_length(body) between 1 and 1000),
  created_at      timestamptz not null default now()
);
create index messages_thread_idx on public.messages (application_id, created_at);
create index messages_sender_idx on public.messages (sender_id, created_at desc);

-- When each person last opened a thread (drives the unread counts).
create table public.message_reads (
  application_id  uuid not null references public.applications (id) on delete cascade,
  user_id         uuid not null references public.profiles (id) on delete cascade,
  read_at         timestamptz not null default now(),
  primary key (application_id, user_id)
);

alter table public.messages      enable row level security;
alter table public.message_reads enable row level security;

grant select on public.messages to authenticated;
create policy messages_read_parties on public.messages for select to authenticated
  using (exists (
    select 1
      from public.applications a
      join public.slots s on s.id = a.slot_id
     where a.id = application_id
       and ((select auth.uid()) = a.applicant_id or (select auth.uid()) = s.poster_id)
  ));
-- message_reads has no policies and no grants: only the functions below touch it.

-- Realtime: deliver new messages (RLS still applies) when the publication exists (hosted Supabase).
do $$
begin
  if exists (select 1 from pg_publication where pubname = 'supabase_realtime') then
    alter publication supabase_realtime add table public.messages;
  end if;
end $$;

-- ---------------------------------------------------------------- send
create or replace function public.send_message(p_application_id uuid, p_body text)
returns public.messages
language plpgsql security definer set search_path = '' as $$
declare
  uid uuid := public._require_user();
  a public.applications;
  poster uuid;
  b text := btrim(coalesce(p_body, ''));
  m public.messages;
begin
  if b = '' then raise exception 'MESSAGE_EMPTY' using errcode = 'P0001'; end if;
  if char_length(b) > 1000 then raise exception 'MESSAGE_TOO_LONG' using errcode = 'P0001'; end if;
  select * into a from public.applications where id = p_application_id;
  if not found then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  select poster_id into poster from public.slots where id = a.slot_id;
  if uid <> a.applicant_id and uid <> poster then raise exception 'APPLICATION_NOT_FOUND' using errcode = 'P0001'; end if;
  if a.status not in ('applied', 'confirmed', 'waitlisted', 'completed') then
    raise exception 'THREAD_CLOSED' using errcode = 'P0001';
  end if;
  if (select count(*) from public.messages where sender_id = uid and created_at > now() - interval '1 minute') >= 20 then
    raise exception 'RATE_LIMITED' using errcode = 'P0001';
  end if;
  insert into public.messages (application_id, sender_id, body) values (a.id, uid, b) returning * into m;
  -- sending counts as reading your own thread
  insert into public.message_reads (application_id, user_id, read_at) values (a.id, uid, now())
    on conflict (application_id, user_id) do update set read_at = excluded.read_at;
  return m;
end $$;

create or replace function public.mark_thread_read(p_application_id uuid) returns void
language plpgsql security definer set search_path = '' as $$
declare uid uuid := public._require_user(); a public.applications; poster uuid;
begin
  select * into a from public.applications where id = p_application_id;
  if not found then return; end if;
  select poster_id into poster from public.slots where id = a.slot_id;
  if uid <> a.applicant_id and uid <> poster then return; end if;
  insert into public.message_reads (application_id, user_id, read_at) values (a.id, uid, now())
    on conflict (application_id, user_id) do update set read_at = excluded.read_at;
end $$;

-- ---------------------------------------------------------------- inbox
create or replace function public.my_threads()
returns table (
  application_id   uuid,
  slot_id          uuid,
  slot_title       text,
  slot_starts_at   timestamptz,
  status           public.application_status,
  other_id         uuid,
  other_name       text,
  other_is_business boolean,
  other_avatar     text,
  last_body        text,
  last_at          timestamptz,
  last_sender_id   uuid,
  unread           integer,
  i_am_poster      boolean
)
language sql stable security definer set search_path = '' as $$
  with mine as (
    select a.id as application_id, a.slot_id, a.status, a.applicant_id, s.poster_id, s.title, s.starts_at
      from public.applications a
      join public.slots s on s.id = a.slot_id
     where (a.applicant_id = auth.uid() or s.poster_id = auth.uid())
       and s.status <> 'draft'
  )
  select
    m.application_id, m.slot_id, m.title, m.starts_at, m.status,
    o.id,
    case when o.is_business then coalesce(o.business_name, o.display_name) else o.display_name end,
    o.is_business, o.avatar_path,
    lm.body, lm.created_at, lm.sender_id,
    (select count(*)::int from public.messages x
      where x.application_id = m.application_id and x.sender_id <> auth.uid()
        and x.created_at > coalesce((select r.read_at from public.message_reads r
                                      where r.application_id = m.application_id and r.user_id = auth.uid()), '-infinity')),
    (m.poster_id = auth.uid())
  from mine m
  join public.profiles o on o.id = case when m.applicant_id = auth.uid() then m.poster_id else m.applicant_id end
  left join lateral (
    select x.body, x.created_at, x.sender_id from public.messages x
     where x.application_id = m.application_id order by x.created_at desc limit 1
  ) lm on true
  where m.status in ('applied', 'confirmed', 'waitlisted', 'completed') or lm.created_at is not null
  order by coalesce(lm.created_at, m.starts_at) desc
  limit 100;
$$;

create or replace function public.unread_message_count() returns integer
language sql stable security definer set search_path = '' as $$
  select coalesce(sum(unread), 0)::int from public.my_threads();
$$;

grant execute on function public.send_message(uuid, text) to anon, authenticated;
grant execute on function public.mark_thread_read(uuid) to anon, authenticated;
grant execute on function public.my_threads() to anon, authenticated;
grant execute on function public.unread_message_count() to anon, authenticated;
