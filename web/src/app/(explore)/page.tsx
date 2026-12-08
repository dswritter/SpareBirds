import Link from "next/link";
import { cookies } from "next/headers";
import { LOC_COOKIE, parseSavedLocation } from "@/lib/saved-location";
import { getViewer } from "@/lib/session";
import { Icon } from "@/components/icons";
import { NotConfigured, LoadError } from "@/components/ui";
import { exploreHref, matchesWhen, parseExplore, whenRange, type ExploreQuery } from "@/lib/explore";
import { dayHeading, istDateKey } from "@/lib/format";
import { friendly, errorCode } from "@/lib/errors";
import type { NearbySlot } from "@/lib/database.types";
import { PrefBar, VerifiedToggle } from "./pref-bar";
import { SlotCard } from "./slot-card";
import { DetailPanel } from "./detail-panel";

export default async function ExplorePage({ searchParams }: PageProps<"/">) {
  const sp = await searchParams;
  const viewer = await getViewer();

  let prefs = null;
  if (viewer.configured && viewer.user) {
    const { data } = await viewer.supabase.from("preferences").select("scope, radius_km, categories, women_safe_first, include_remote, city").maybeSingle();
    prefs = data;
  }
  const saved = parseSavedLocation((await cookies()).get(LOC_COOKIE)?.value);
  const q = parseExplore(sp, prefs, viewer.profile?.city ?? null, saved);

  let slots: NearbySlot[] = [];
  let loadError: string | null = null;
  if (viewer.configured) {
    const { from, to } = whenRange(q.when);
    const { data, error } = await viewer.supabase.rpc("slots_nearby", {
      p_lat: q.lat,
      p_lng: q.lng,
      p_scope: q.scope,
      p_radius_km: q.km,
      p_city: q.city,
      p_from: from.toISOString(),
      p_to: to.toISOString(),
      p_categories: q.cats,
      p_limit: 50,
      p_include_remote: q.scope === "remote" || q.remote,
    });
    if (error) loadError = friendly(errorCode(error));
    slots = (data ?? []).filter((s) => matchesWhen(q.when, s.starts_at) && (!q.verified || s.poster_verified));
    if (prefs?.women_safe_first) {
      // Women-only slots and verified posters first, keeping the server's order otherwise.
      const rank = (s: NearbySlot) => (s.policy === "women_only" ? 0 : s.poster_verified ? 1 : 2);
      slots = slots.map((s, i) => ({ s, i })).sort((a, b) => rank(a.s) - rank(b.s) || a.i - b.i).map((x) => x.s);
    }
  }

  const groups = new Map<string, NearbySlot[]>();
  for (const s of slots) {
    const k = istDateKey(s.starts_at);
    groups.set(k, [...(groups.get(k) ?? []), s]);
  }

  const heading =
    q.when === "weekend" ? "Up for grabs this weekend" : q.when === "evenings" ? "Weekday evenings up for grabs" : "Up for grabs in the next 7 days";
  const where =
    q.scope === "remote" ? "remote, from anywhere" : `${q.scope === "city" ? `across ${q.city}` : "near you"}${q.remote ? ", plus remote" : ""}`;

  return (
    <>
      {!viewer.user ? (
        <div className="guestbar">
          <Icon name="eye" />
          <span>
            <b>You&apos;re looking around as a guest.</b>
            <span className="long"> Showing slots near {q.place.split(",")[0]}. Sign in to book, post or save.</span>
          </span>
          <Link href="/signin" className="link">
            Sign in
          </Link>
        </div>
      ) : null}
      <PrefBar q={q} />
      <div className="workspace">
        <section aria-labelledby="feed-h">
          <div className="section-title">
            <div style={{ display: "flex", alignItems: "baseline", gap: 14, flexWrap: "wrap", minWidth: 0 }}>
              <h1 id="feed-h">{heading}</h1>
              {viewer.configured ? (
                <span className="muted">
                  {slots.length} slot{slots.length === 1 ? "" : "s"} · posted by people and businesses {where}
                </span>
              ) : null}
            </div>
            <VerifiedToggle q={q} />
          </div>
          {!viewer.configured ? (
            <NotConfigured what="The Explore feed" />
          ) : loadError ? (
            <LoadError message={loadError} />
          ) : slots.length === 0 ? (
            <EmptyFeed q={q} />
          ) : (
            <div className="feed">
              {[...groups.entries()].map(([key, list]) => (
                <div key={key} className="feed" role="list" aria-label={dayHeading(list[0].starts_at)}>
                  <div className="daygroup">{dayHeading(list[0].starts_at)}</div>
                  {list.map((s) => (
                    <SlotCard key={s.id} s={s} selected={s.id === q.slot} href={exploreHref(q, { slot: s.id })} />
                  ))}
                </div>
              ))}
            </div>
          )}
        </section>
        <aside className={q.slot ? "has-detail" : undefined} aria-label="Slot details">
          {q.slot && viewer.configured ? (
            <>
              <Link href={exploreHref(q, { slot: null })} className="detail-scrim" aria-label="Close details" scroll={false} />
              <DetailPanel slotId={q.slot} closeHref={exploreHref(q, { slot: null })} />
            </>
          ) : (
            <div className="panel empty">
              <span className="board lg c-promo" style={{ transform: "rotate(-2deg)" }}>
                PICK A SLOT
              </span>
              <h3>See the details</h3>
              <p>Choose a slot to see where it is, what you&apos;ll do and who posted it.</p>
            </div>
          )}
        </aside>
      </div>
    </>
  );
}

function EmptyFeed({ q }: { q: ExploreQuery }) {
  return (
    <div className="panel empty">
      <span className="board c-remote">NOTHING YET</span>
      <h3>No slots match right now</h3>
      <p>Try a wider distance, more days or more kinds of work.</p>
      <div className="foot-actions" style={{ justifyContent: "center" }}>
        {q.scope === "nearby" ? (
          <Link className="btn btn-ghost btn-sm" href={exploreHref(q, { scope: "city" })}>
            Show the whole city
          </Link>
        ) : null}
        {q.when !== "week" ? (
          <Link className="btn btn-ghost btn-sm" href={exploreHref(q, { when: "week" })}>
            Next 7 days
          </Link>
        ) : null}
      </div>
    </div>
  );
}
