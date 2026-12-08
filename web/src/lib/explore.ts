import { CATEGORIES, type Category } from "@/lib/categories";
import { istHour, istStartOfDay, istWeekdayIndex } from "@/lib/format";
import type { Enums } from "@/lib/database.types";

export type When = "weekend" | "week" | "evenings";
export type Scope = Enums<"explore_scope">;

export type ExploreQuery = {
  scope: Scope;
  km: number;
  when: When;
  cats: Category[];
  verified: boolean;
  /** Mix remote slots into the nearby / city feeds. */
  remote: boolean;
  lat: number;
  lng: number;
  place: string;
  city: string;
  slot: string | null;
};

// Guests (and anyone without a location) start in Koramangala, Bengaluru: launch city.
export const DEFAULT_PLACE = { lat: 12.9352, lng: 77.6245, place: "Koramangala, Bengaluru", city: "Bengaluru" };

type SP = Record<string, string | string[] | undefined>;
const one = (v: string | string[] | undefined) => (Array.isArray(v) ? v[0] : v);

export function parseExplore(
  sp: SP,
  prefs: { scope: Scope; radius_km: number; categories: Category[]; include_remote?: boolean; city?: string | null } | null,
  city: string | null,
  saved: { lat: number; lng: number; area: string; city: string } | null = null,
): ExploreQuery {
  const scopeRaw = one(sp.scope);
  const scope: Scope = scopeRaw === "nearby" || scopeRaw === "city" || scopeRaw === "remote" ? scopeRaw : (prefs?.scope ?? "nearby");
  const kmRaw = Number(one(sp.km));
  const km = Number.isFinite(kmRaw) && kmRaw >= 1 && kmRaw <= 50 ? Math.round(kmRaw) : (prefs?.radius_km ?? 5);
  const whenRaw = one(sp.when);
  const when: When = whenRaw === "week" || whenRaw === "evenings" ? whenRaw : "weekend";
  const catRaw = one(sp.cat);
  const fromUrl = catRaw ? (catRaw.split(",").filter((c) => (CATEGORIES as string[]).includes(c)) as Category[]) : null;
  const cats = fromUrl && fromUrl.length ? fromUrl : prefs?.categories?.length ? prefs.categories : CATEGORIES;
  const lat = Number(one(sp.lat));
  const lng = Number(one(sp.lng));
  const hasLoc = Number.isFinite(lat) && Number.isFinite(lng) && Math.abs(lat) <= 90 && Math.abs(lng) <= 180 && one(sp.lat) !== undefined;
  const slot = one(sp.slot) ?? null;
  const remoteRaw = one(sp.remote);
  const cityRaw = one(sp.city)?.trim().slice(0, 60);
  return {
    scope,
    km,
    when,
    cats,
    verified: one(sp.verified) === "1",
    remote: remoteRaw === "0" ? false : remoteRaw === "1" ? true : (prefs?.include_remote ?? true),
    lat: hasLoc ? lat : (saved?.lat ?? DEFAULT_PLACE.lat),
    lng: hasLoc ? lng : (saved?.lng ?? DEFAULT_PLACE.lng),
    place: hasLoc ? (one(sp.place)?.slice(0, 60) ?? "Near you") : saved ? saved.area || saved.city || "Near you" : DEFAULT_PLACE.place,
    city: cityRaw || prefs?.city || city || saved?.city || DEFAULT_PLACE.city,
    slot: slot && /^[0-9a-f-]{36}$/i.test(slot) ? slot : null,
  };
}

/** [from, to) for the "When" chips, in UTC, based on IST calendar days. */
export function whenRange(when: When, now = new Date()): { from: Date; to: Date } {
  const today = istStartOfDay(now);
  const day = 24 * 3600 * 1000;
  if (when === "weekend") {
    const idx = istWeekdayIndex(now); // 0 = Mon
    const sat = new Date(today.getTime() + (idx <= 5 ? 5 - idx : -1) * day);
    const mon = new Date(sat.getTime() + 2 * day);
    return { from: new Date(Math.max(now.getTime(), sat.getTime())), to: mon };
  }
  return { from: now, to: new Date(today.getTime() + 8 * day) };
}

export function matchesWhen(when: When, startsAt: string) {
  if (when !== "evenings") return true;
  return istWeekdayIndex(startsAt) < 5 && istHour(startsAt) >= 17;
}

export function exploreHref(q: ExploreQuery, patch: Partial<ExploreQuery> & { slot?: string | null }) {
  const m = { ...q, ...patch };
  const p = new URLSearchParams();
  p.set("scope", m.scope);
  if (m.scope === "nearby") p.set("km", String(m.km));
  p.set("when", m.when);
  if (m.cats.length && m.cats.length < CATEGORIES.length) p.set("cat", m.cats.join(","));
  if (m.verified) p.set("verified", "1");
  if (m.scope !== "remote") p.set("remote", m.remote ? "1" : "0");
  if (m.scope === "city") p.set("city", m.city);
  if (m.lat !== DEFAULT_PLACE.lat || m.lng !== DEFAULT_PLACE.lng) {
    p.set("lat", m.lat.toFixed(5));
    p.set("lng", m.lng.toFixed(5));
    p.set("place", m.place);
  }
  if (m.slot) p.set("slot", m.slot);
  return `/?${p.toString()}`;
}
