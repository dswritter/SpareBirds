-- Preferences are asked once (onboarded_at), remote work can be mixed into the nearby / city
-- feeds (include_remote), and "Whole city" can target a city other than the profile's (city).

alter table public.preferences
  add column onboarded_at   timestamptz,
  add column include_remote boolean not null default true,
  add column city           text check (city is null or char_length(city) between 2 and 60);

-- Everyone who already has an account has been through (or past) the first-run step.
update public.preferences set onboarded_at = coalesce(updated_at, now());

grant update (onboarded_at, include_remote, city) on public.preferences to authenticated;

-- Adding a parameter changes the signature, so replace the old function rather than overloading it.
drop function public.slots_nearby(double precision, double precision, public.explore_scope, integer, text,
                                  timestamptz, timestamptz, public.slot_category[], integer, integer, integer);

create function public.slots_nearby(
  p_lat            double precision default null,
  p_lng            double precision default null,
  p_scope          public.explore_scope default 'nearby',
  p_radius_km      integer default 5,
  p_city           text default null,
  p_from           timestamptz default now(),
  p_to             timestamptz default now() + interval '14 days',
  p_categories     public.slot_category[] default null,
  p_min_pay        integer default 0,
  p_limit          integer default 30,
  p_offset         integer default 0,
  p_include_remote boolean default true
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
  with_remote boolean := coalesce(p_include_remote, true);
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
           when 'city'   then (with_remote and s.is_remote)
                              or (not s.is_remote and (p_city is null or lower(s.city) = lower(p_city)))
           else (with_remote and s.is_remote)
                or (not s.is_remote and extensions.st_dwithin(s.location, origin, radius_m))
         end
   order by coalesce(s.boosted_until > now(), false) desc, s.starts_at,
            case when origin is not null and s.location is not null
                 then extensions.st_distance(s.location, origin) end nulls last
   limit least(greatest(coalesce(p_limit, 30), 1), 50)
  offset greatest(coalesce(p_offset, 0), 0);
end $$;

revoke execute on function public.slots_nearby(double precision, double precision, public.explore_scope, integer, text,
                                               timestamptz, timestamptz, public.slot_category[], integer, integer, integer,
                                               boolean) from public;
grant execute on function public.slots_nearby(double precision, double precision, public.explore_scope, integer, text,
                                              timestamptz, timestamptz, public.slot_category[], integer, integer, integer,
                                              boolean) to anon, authenticated;
