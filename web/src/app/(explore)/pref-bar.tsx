"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { Icon } from "@/components/icons";
import { CATEGORIES, CATEGORY_LABEL, type Category } from "@/lib/categories";
import { CITY_SUGGESTIONS } from "@/lib/cities";
import { exploreHref, type ExploreQuery, type When } from "@/lib/explore";

const RADII = [2, 5, 10, 20, 50];

/** Distance segment, days, type chips and the verified-only toggle. State lives in the URL. */
export function PrefBar({ q }: { q: ExploreQuery }) {
  const router = useRouter();
  const [pending, start] = useTransition();
  const [locating, setLocating] = useState(false);
  const [cityDraft, setCityDraft] = useState(q.city);
  const [shownCity, setShownCity] = useState(q.city);
  if (shownCity !== q.city) {
    setShownCity(q.city);
    setCityDraft(q.city);
  }
  const commitCity = () => {
    const c = cityDraft.trim().replace(/\s+/g, " ").slice(0, 60);
    if (c.length >= 2 && c.toLowerCase() !== q.city.toLowerCase()) go({ city: c });
    else setCityDraft(q.city);
  };
  const go = (patch: Partial<ExploreQuery>) => start(() => router.push(exploreHref(q, { ...patch, slot: null }), { scroll: false }));

  const toggleCat = (c: Category) => {
    const has = q.cats.includes(c);
    const next = has ? q.cats.filter((x) => x !== c) : [...q.cats, c];
    go({ cats: next.length ? next : [c] });
  };

  const locate = () => {
    if (!navigator.geolocation) return;
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLocating(false);
        go({ lat: pos.coords.latitude, lng: pos.coords.longitude, place: "Near you", scope: "nearby" });
      },
      () => setLocating(false),
      { enableHighAccuracy: false, timeout: 8000, maximumAge: 600000 },
    );
  };

  const whenChip = (w: When, label: string) => (
    <button className="chip" aria-pressed={q.when === w} onClick={() => go({ when: w })}>
      {label}
    </button>
  );

  return (
    <div className="prefbar" aria-busy={pending}>
      <span className="where">
        <Icon name="pin" />
        {q.scope === "remote" ? (
          "Anywhere"
        ) : q.scope === "city" ? (
          <>
            All of
            <input
              className="city-in"
              aria-label="City"
              title="Change the city"
              list="explore-cities"
              maxLength={60}
              value={cityDraft}
              onChange={(e) => setCityDraft(e.target.value)}
              onBlur={commitCity}
              onKeyDown={(e) => {
                if (e.key === "Enter") e.currentTarget.blur();
                if (e.key === "Escape") setCityDraft(q.city);
              }}
              size={Math.max(6, cityDraft.length)}
            />
            <datalist id="explore-cities">
              {CITY_SUGGESTIONS.map((c) => (
                <option key={c} value={c} />
              ))}
            </datalist>
          </>
        ) : (
          q.place.split(",")[0]
        )}
        {q.scope !== "remote" ? (
          <button onClick={locate} disabled={locating} aria-label="Use my current location" title="Use my current location" className="locate">
            <Icon name="locate" />
            {locating ? <span>Locating…</span> : null}
          </button>
        ) : null}
      </span>
      <div className="seg" role="group" aria-label="Distance">
        <button
          aria-pressed={q.scope === "nearby"}
          title={q.scope === "nearby" ? "Click again to change the distance" : undefined}
          onClick={() => go(q.scope === "nearby" ? { km: RADII[(RADII.indexOf(q.km) + 1) % RADII.length] ?? 5 } : { scope: "nearby" })}
        >
          Within {q.km} km
        </button>
        <button aria-pressed={q.scope === "city"} onClick={() => go({ scope: "city" })}>
          Whole city
        </button>
        <button aria-pressed={q.scope === "remote"} onClick={() => go({ scope: "remote" })}>
          Remote only
        </button>
      </div>
      {q.scope !== "remote" ? (
        <button className="chip" aria-pressed={q.remote} onClick={() => go({ remote: !q.remote })} title="Mix remote work into this feed">
          + Remote
        </button>
      ) : null}
      <span className="sep" />
      <span className="lbl">When</span>
      {whenChip("weekend", "This weekend")}
      {whenChip("week", "7 days")}
      {whenChip("evenings", "Weekday evenings")}
      <span className="sep" />
      <span className="lbl">Type</span>
      {CATEGORIES.map((c) => (
        <button key={c} className={`chip dot c-${c}`} aria-pressed={q.cats.includes(c)} onClick={() => toggleCat(c)}>
          {CATEGORY_LABEL[c]}
        </button>
      ))}
    </div>
  );
}

export function VerifiedToggle({ q }: { q: ExploreQuery }) {
  const router = useRouter();
  const [pending, start] = useTransition();
  return (
    <button
      className="switch-row"
      role="switch"
      aria-checked={q.verified}
      disabled={pending}
      onClick={() => start(() => router.push(exploreHref(q, { verified: !q.verified, slot: null }), { scroll: false }))}
    >
      <span className="toggle" aria-checked={q.verified} />
      Verified posters only
    </button>
  );
}
