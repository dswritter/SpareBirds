// Times are stored in UTC and always shown in IST. Money is whole rupees, en-IN.
export const IST = "Asia/Kolkata";
const IST_OFFSET_MIN = 330;

const rupee = new Intl.NumberFormat("en-IN", { style: "currency", currency: "INR", maximumFractionDigits: 0 });
export const inr = (n: number | null | undefined) => rupee.format(n ?? 0);

type Parts = { weekday: string; day: number; month: string; year: number; hour: number; minute: number };

function parts(iso: string | Date): Parts {
  const d = typeof iso === "string" ? new Date(iso) : iso;
  const f = new Intl.DateTimeFormat("en-IN", {
    timeZone: IST,
    weekday: "short",
    day: "numeric",
    month: "short",
    year: "numeric",
    hour: "numeric",
    minute: "2-digit",
    hourCycle: "h23",
  }).formatToParts(d);
  const get = (t: string) => f.find((p) => p.type === t)?.value ?? "";
  return {
    weekday: get("weekday"),
    day: Number(get("day")),
    month: get("month"),
    year: Number(get("year")),
    hour: Number(get("hour")) % 24,
    minute: Number(get("minute")),
  };
}

/** "10 AM", "7:30 PM". With `bare`, drops AM/PM (used when both ends share it). */
function clock(p: Parts, bare = false) {
  const h12 = p.hour % 12 === 0 ? 12 : p.hour % 12;
  const mm = p.minute ? `:${String(p.minute).padStart(2, "0")}` : "";
  return bare ? `${h12}${mm}` : `${h12}${mm} ${p.hour < 12 ? "AM" : "PM"}`;
}

/** Board lettering: "10 AM – 2 PM", or with day: "SAT 10 AM – 2 PM". */
export function boardLabel(startIso: string, endIso: string, opts: { day?: boolean; compact?: boolean } = {}) {
  const s = parts(startIso);
  const e = parts(endIso);
  const sameHalf = s.hour < 12 === e.hour < 12;
  let range: string;
  if (opts.compact) {
    // "10–2", "7–9 PM"
    range = `${clock(s, true)}–${clock(e, true)}`;
  } else {
    range = sameHalf ? `${clock(s, true)} – ${clock(e)}` : `${clock(s)} – ${clock(e)}`;
  }
  return opts.day ? `${s.weekday.toUpperCase()} ${range}` : range;
}

export function durationLabel(startIso: string, endIso: string) {
  const mins = Math.round((new Date(endIso).getTime() - new Date(startIso).getTime()) / 60000);
  const h = Math.floor(mins / 60);
  const m = mins % 60;
  if (!h) return `${m} min`;
  return m ? `${h} h ${m} min` : `${h} hour${h === 1 ? "" : "s"}`;
}

/** "Saturday 14 Dec" in IST. */
export function dayHeading(iso: string) {
  return new Intl.DateTimeFormat("en-IN", { timeZone: IST, weekday: "long", day: "numeric", month: "short" }).format(
    new Date(iso),
  );
}

/** "Sat 14 Dec" */
export function shortDate(iso: string) {
  return new Intl.DateTimeFormat("en-IN", { timeZone: IST, weekday: "short", day: "numeric", month: "short" }).format(
    new Date(iso),
  );
}

export function monthYear(iso: string) {
  return new Intl.DateTimeFormat("en-IN", { timeZone: IST, month: "short", year: "numeric" }).format(new Date(iso));
}

/** yyyy-mm-dd of an instant, in IST. */
export function istDateKey(iso: string | Date) {
  return new Intl.DateTimeFormat("en-CA", { timeZone: IST, year: "numeric", month: "2-digit", day: "2-digit" }).format(
    typeof iso === "string" ? new Date(iso) : iso,
  );
}

export function istHour(iso: string) {
  return parts(iso).hour;
}

/** 0 = Monday … 6 = Sunday, in IST. */
export function istWeekdayIndex(iso: string | Date) {
  const wd = parts(iso).weekday;
  return ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].indexOf(wd);
}

/** Midnight IST of the day containing `d`, as a UTC Date. */
export function istStartOfDay(d: Date) {
  const shifted = new Date(d.getTime() + IST_OFFSET_MIN * 60000);
  shifted.setUTCHours(0, 0, 0, 0);
  return new Date(shifted.getTime() - IST_OFFSET_MIN * 60000);
}

/** Converts an IST wall-clock date ("2026-12-14") and time ("10:00") to a UTC ISO string. */
export function istToUtcIso(date: string, time: string) {
  const [y, mo, d] = date.split("-").map(Number);
  const [h, mi] = time.split(":").map(Number);
  if ([y, mo, d, h, mi].some((n) => Number.isNaN(n))) return null;
  return new Date(Date.UTC(y, mo - 1, d, h, mi) - IST_OFFSET_MIN * 60000).toISOString();
}

export function distanceLabel(m: number | null | undefined) {
  if (m == null) return null;
  return m < 1000 ? `${Math.max(100, Math.round(m / 100) * 100)} m` : `${(m / 1000).toFixed(1)} km`;
}

export function initials(name: string | null | undefined) {
  const w = (name ?? "?").trim().split(/\s+/).filter(Boolean);
  return ((w[0]?.[0] ?? "?") + (w.length > 1 ? (w[w.length - 1][0] ?? "") : (w[0]?.[1] ?? ""))).toUpperCase();
}

/** Short public name, e.g. "Meera Iyer" → "Meera I." (businesses keep their full name). */
export function shortName(name: string, isBusiness = false) {
  if (isBusiness) return name;
  const w = name.trim().split(/\s+/);
  return w.length > 1 ? `${w[0]} ${w[w.length - 1][0]}.` : name;
}

export function relativeTime(iso: string) {
  const diff = (Date.now() - new Date(iso).getTime()) / 1000;
  if (diff < 60) return "just now";
  if (diff < 3600) return `${Math.floor(diff / 60)} min ago`;
  if (diff < 86400) return `${Math.floor(diff / 3600)} h ago`;
  if (diff < 7 * 86400) return `${Math.floor(diff / 86400)} d ago`;
  return shortDate(iso);
}

/** Milliseconds from now until `iso` (negative once it has passed). Server Components render once per request. */
export function msUntil(iso: string) {
  return new Date(iso).getTime() - Date.now();
}

/** ISO timestamp `days` days ago. */
export function daysAgoIso(days: number) {
  return new Date(Date.now() - days * 86400000).toISOString();
}
