"use client";

import { useState, useTransition } from "react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { savePreferences, type PreferencesInput } from "@/app/actions";
import { useApp } from "@/components/app-context";
import { CATEGORIES, CATEGORY_LABEL } from "@/lib/categories";

const DAYS = ["M", "T", "W", "T", "F", "S", "S"];
const DAY_NAMES = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
const PARTS = ["Morning", "Afternoon", "Evening"];

/** availability: 21 chars, Monday→Sunday × (morning, afternoon, evening). */
const idx = (day: number, part: number) => day * 3 + part;

export function PreferencesForm({
  initial,
  next,
  editing,
  isBusiness,
  area,
}: {
  initial: PreferencesInput;
  next: string;
  editing: boolean;
  isBusiness: boolean;
  area: string | null;
}) {
  const [p, setP] = useState<PreferencesInput>(initial);
  const [error, setError] = useState<string | null>(null);
  const [pending, start] = useTransition();
  const router = useRouter();
  const { toast } = useApp();
  const set = <K extends keyof PreferencesInput>(k: K, v: PreferencesInput[K]) => setP((x) => ({ ...x, [k]: v }));

  const toggleCell = (i: number) => {
    const a = p.availability.split("");
    a[i] = a[i] === "1" ? "0" : "1";
    set("availability", a.join(""));
  };

  const save = () =>
    start(async () => {
      setError(null);
      const res = await savePreferences(p);
      if (!res.ok) return setError(res.message);
      toast("Preferences saved. Explore is tuned to them now.");
      router.push(next);
      router.refresh();
    });

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        save();
      }}
    >
      <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between" }}>
        <span className="muted" style={{ fontSize: 14, fontWeight: 600 }}>
          {editing ? "Explore preferences" : "Step 2 of 3"}
        </span>
        <Link href={next} className="link" style={{ fontSize: 14 }}>
          {editing ? "Cancel" : "Skip"}
        </Link>
      </div>
      {!editing ? (
        <div className="progress" style={{ marginTop: 10 }} aria-hidden="true">
          <i className="on" />
          <i className="on" />
          <i />
        </div>
      ) : null}
      <h1 className="m-title">Where and when should we look?</h1>
      <p className="m-sub">
        This tunes Explore. Posting a slot works anywhere.
        {isBusiness ? " As a business you only post, so this just sets what you see in Explore." : ""}
      </p>

      <div className="m-q" id="q-dist">
        How far will you travel?
      </div>
      <div className="radius">
        <div className="seg full" role="group" aria-labelledby="q-dist">
          {(["nearby", "city", "remote"] as const).map((s) => (
            <button type="button" key={s} aria-pressed={p.scope === s} onClick={() => set("scope", s)}>
              {s === "nearby" ? "Nearby" : s === "city" ? "Whole city" : "Remote"}
            </button>
          ))}
        </div>
        {p.scope === "nearby" ? (
          <>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "baseline", marginTop: 14 }}>
              <label htmlFor="radius" style={{ fontWeight: 600 }}>
                Within <b style={{ fontSize: 20 }}>{p.radiusKm} km</b>
              </label>
              {area ? (
                <span className="muted" style={{ fontSize: 13 }}>
                  of {area}
                </span>
              ) : null}
            </div>
            <input
              id="radius"
              className="range-input"
              type="range"
              min={1}
              max={50}
              value={p.radiusKm}
              onChange={(e) => set("radiusKm", Number(e.target.value))}
            />
            <div className="range-scale" aria-hidden="true">
              <span>1 km</span>
              <span>25</span>
              <span>50 km</span>
            </div>
          </>
        ) : (
          <p className="hint" style={{ marginTop: 12 }}>
            {p.scope === "city" ? "Slots anywhere in your city, plus remote work." : "Only remote work you can do from home."}
          </p>
        )}
      </div>

      <div className="m-q" id="q-when">
        When are you usually free?
      </div>
      <div className="avail" role="group" aria-labelledby="q-when">
        <span />
        {DAYS.map((d, i) => (
          <span key={i} aria-hidden="true">
            {d}
          </span>
        ))}
        {PARTS.map((part, pi) => (
          <div key={part} style={{ display: "contents" }}>
            <span className="r">{part}</span>
            {DAY_NAMES.map((dn, di) => (
              <button
                type="button"
                key={dn}
                aria-pressed={p.availability[idx(di, pi)] === "1"}
                aria-label={`${dn} ${part.toLowerCase()}`}
                onClick={() => toggleCell(idx(di, pi))}
              />
            ))}
          </div>
        ))}
      </div>

      <div className="m-q" id="q-types">
        What kind of work?
      </div>
      <div className="catpick" role="group" aria-labelledby="q-types">
        {CATEGORIES.map((c) => (
          <button
            type="button"
            key={c}
            className={`chip dot c-${c}`}
            aria-pressed={p.categories.includes(c)}
            onClick={() =>
              set("categories", p.categories.includes(c) ? p.categories.filter((x) => x !== c) : [...p.categories, c])
            }
          >
            {CATEGORY_LABEL[c]}
          </button>
        ))}
      </div>

      <div className="m-q">
        <label htmlFor="minpay">Minimum pay per slot</label>
      </div>
      <div className="phonein" style={{ maxWidth: 220 }}>
        <span>₹</span>
        <input
          id="minpay"
          inputMode="numeric"
          value={p.minPay || ""}
          placeholder="0"
          onChange={(e) => set("minPay", Number(e.target.value.replace(/\D/g, "")) || 0)}
        />
      </div>

      <button type="button" className="safety" role="switch" aria-checked={p.womenSafeFirst} onClick={() => set("womenSafeFirst", !p.womenSafeFirst)}>
        <span className="toggle" aria-checked={p.womenSafeFirst} />
        <span>
          <b>Prefer women-safe gigs</b>
          <small>Verified posters, public venues and women-only slots first.</small>
        </span>
      </button>

      {error ? (
        <p className="err" role="alert" style={{ marginTop: 14 }}>
          {error}
        </p>
      ) : null}
      <div className="foot-actions">
        <button className="btn btn-primary" style={{ flex: 1, height: 52 }} disabled={pending}>
          {pending ? "Saving…" : editing ? "Save preferences" : "Save and start exploring"}
        </button>
      </div>
    </form>
  );
}
