"use client";

import { useMemo, useState } from "react";
import { durationLabel, istDateKey, istStartOfDay, istToUtcIso } from "@/lib/format";

export type SlotTime = { date: string; from: string; to: string };

const DAY_MS = 86400000;
const DURATIONS = [2, 3, 4, 6, 8];
const PARTS = [
  { label: "Morning", from: "09:00", to: "13:00" },
  { label: "Afternoon", from: "13:00", to: "17:00" },
  { label: "Evening", from: "17:00", to: "21:00" },
  { label: "Full day", from: "09:00", to: "18:00" },
];

/** Start times every 30 minutes, 6:00 AM to 10:30 PM. */
const STARTS = Array.from({ length: 34 }, (_, i) => {
  const mins = 6 * 60 + i * 30;
  return `${String(Math.floor(mins / 60)).padStart(2, "0")}:${String(mins % 60).padStart(2, "0")}`;
});

const toMins = (t: string) => Number(t.slice(0, 2)) * 60 + Number(t.slice(3, 5));
const fromMins = (m: number) => {
  const x = ((m % 1440) + 1440) % 1440;
  return `${String(Math.floor(x / 60)).padStart(2, "0")}:${String(x % 60).padStart(2, "0")}`;
};
const clock = (t: string) => {
  const h = Number(t.slice(0, 2));
  const m = t.slice(3, 5);
  return `${h % 12 || 12}:${m} ${h < 12 ? "AM" : "PM"}`;
};
const at = (key: string) => new Date(`${key}T12:00:00+05:30`);
const wd = (key: string) => at(key).toLocaleDateString("en-IN", { weekday: "short", timeZone: "Asia/Kolkata" });
const dm = (key: string) => at(key).toLocaleDateString("en-IN", { day: "numeric", month: "short", timeZone: "Asia/Kolkata" });
const dayLabel = (key: string) => `${wd(key)} ${dm(key)}`;

/**
 * When the slot happens: pick a day chip (or any date), pick a start time, then how long it runs.
 * Value is the same { date, from, to } the form already used, so nothing downstream changes.
 */
export function SlotTimePicker({ value, onChange }: { value: SlotTime; onChange: (v: SlotTime) => void }) {
  const { date, from, to } = value;
  const [customEnd, setCustomEnd] = useState(false);
  const [now] = useState(() => Date.now());

  const days = useMemo(() => {
    const base = istStartOfDay(new Date()).getTime() + 12 * 3600000;
    return Array.from({ length: 7 }, (_, i) => {
      const key = istDateKey(new Date(base + i * DAY_MS));
      const top = i === 0 ? "Today" : i === 1 ? "Tomorrow" : null;
      return { key, top: top ?? wd(key), sub: dm(key) };
    });
  }, []);
  const inRow = days.some((d) => d.key === date);

  const lengthMins = (toMins(to) - toMins(from) + 1440) % 1440 || 1440;
  const startIso = istToUtcIso(date, from);
  const endIso = startIso
    ? (() => {
        const e = istToUtcIso(date, to);
        if (!e) return null;
        return new Date(e) <= new Date(startIso) ? new Date(new Date(e).getTime() + DAY_MS).toISOString() : e;
      })()
    : null;

  const setFrom = (f: string) => {
    // keep the same length when the start moves
    onChange({ date, from: f, to: fromMins(toMins(f) + lengthMins) });
  };
  const setHours = (h: number) => {
    setCustomEnd(false);
    onChange({ date, from, to: fromMins(toMins(from) + h * 60) });
  };
  const startPassed = (t: string) => {
    const iso = istToUtcIso(date, t);
    return iso ? new Date(iso).getTime() <= now : false;
  };

  return (
    <div className="slottime">
      <div className="field">
        <span className="lab" id="p-day">
          Day
        </span>
        <div className="daypick" role="group" aria-labelledby="p-day">
          {days.map((d) => (
            <button type="button" key={d.key} className="daychip" aria-pressed={date === d.key} onClick={() => onChange({ ...value, date: d.key })}>
              <b>{d.top}</b>
              <small>{d.sub}</small>
            </button>
          ))}
          <label className="daychip other" aria-pressed={!inRow}>
            <b>{inRow ? "Other" : wd(date)}</b>
            <small>{inRow ? "date…" : dm(date)}</small>
            <input
              type="date"
              aria-label="Pick another date"
              required
              min={istDateKey(new Date())}
              value={date}
              onChange={(e) => e.target.value && onChange({ ...value, date: e.target.value })}
            />
          </label>
        </div>
      </div>

      <div className="field">
        <span className="lab" id="p-part">
          Part of the day
        </span>
        <div className="catpick" role="group" aria-labelledby="p-part">
          {PARTS.map((p) => (
            <button
              type="button"
              key={p.label}
              className="chip"
              aria-pressed={from === p.from && to === p.to}
              onClick={() => {
                setCustomEnd(false);
                onChange({ date, from: p.from, to: p.to });
              }}
            >
              {p.label}
            </button>
          ))}
        </div>
      </div>

      <div className="row2">
        <div className="field">
          <label htmlFor="p-from">Starts at</label>
          <select id="p-from" className="input" value={from} onChange={(e) => setFrom(e.target.value)}>
            {STARTS.map((t) => (
              <option key={t} value={t} disabled={startPassed(t)}>
                {clock(t)}
              </option>
            ))}
          </select>
        </div>
        <div className="field">
          <label htmlFor="p-to">{customEnd ? "Ends at" : "How long"}</label>
          {customEnd ? (
            <select id="p-to" className="input" value={to} onChange={(e) => onChange({ date, from, to: e.target.value })}>
              {Array.from({ length: 48 }, (_, i) => fromMins(i * 30)).map((t) => (
                <option key={t} value={t}>
                  {clock(t)}
                </option>
              ))}
            </select>
          ) : (
            <div className="seg full" id="p-to" role="group" aria-label="Duration in hours">
              {DURATIONS.map((h) => (
                <button type="button" key={h} aria-pressed={lengthMins === h * 60} onClick={() => setHours(h)}>
                  {h}h
                </button>
              ))}
            </div>
          )}
          <button type="button" className="linkbtn" onClick={() => setCustomEnd((v) => !v)}>
            {customEnd ? "Pick a duration instead" : "Set an exact end time"}
          </button>
        </div>
      </div>

      <p className="timesum" role="status">
        {startIso && endIso ? (
          <>
            <b>{dayLabel(date)}</b>, {clock(from)} to {clock(to)} · {durationLabel(startIso, endIso)} · IST
          </>
        ) : (
          "Pick a day and a start time."
        )}
      </p>
    </div>
  );
}
