"use client";

import { useMemo, useState, useTransition, type ReactNode } from "react";
import { useRouter } from "next/navigation";
import { createSlot } from "@/app/actions";
import { useApp } from "@/components/app-context";
import { Board } from "@/components/ui";
import { Icon } from "@/components/icons";
import { LocationInput, type PlaceValue } from "@/components/location-input";
import { CATEGORIES, CATEGORY_SHORT, type Category } from "@/lib/categories";
import { durationLabel, inr, istDateKey, istStartOfDay, istToUtcIso, istWeekdayIndex } from "@/lib/format";
import type { Enums } from "@/lib/database.types";

function nextSaturday() {
  const now = new Date();
  const idx = istWeekdayIndex(now);
  const add = idx < 5 ? 5 - idx : idx === 5 ? 7 : 6;
  return istDateKey(new Date(istStartOfDay(now).getTime() + add * 86400000 + 12 * 3600000));
}

export function PostForm({
  defaults,
  posterName,
  disabled,
  notice,
}: {
  defaults: { city: string; area: string };
  posterName?: string;
  disabled?: boolean;
  notice?: ReactNode;
}) {
  const router = useRouter();
  const { toast, openGate } = useApp();
  const [pending, start] = useTransition();
  const [error, setError] = useState<string | null>(null);

  const [title, setTitle] = useState("");
  const [category, setCategory] = useState<Category>("events");
  const [date, setDate] = useState(nextSaturday);
  const [from, setFrom] = useState("10:00");
  const [to, setTo] = useState("14:00");
  const [seats, setSeats] = useState(2);
  const [pay, setPay] = useState(600);
  const [policy, setPolicy] = useState<Enums<"booking_policy">>("anyone_verified");
  const [mode, setMode] = useState<Enums<"booking_mode">>("instant");
  const [isRemote, setIsRemote] = useState(false);
  const [place, setPlace] = useState<PlaceValue>({ lat: null, lng: null, addressText: "", areaText: defaults.area, city: defaults.city });
  const [description, setDescription] = useState("");
  const [reportNote, setReportNote] = useState("");

  const startsAt = useMemo(() => istToUtcIso(date, from), [date, from]);
  const endsAt = useMemo(() => {
    if (!startsAt) return null;
    const e = istToUtcIso(date, to);
    if (!e) return null;
    // An end time before the start means the slot runs past midnight.
    return new Date(e) <= new Date(startsAt) ? new Date(new Date(e).getTime() + 86400000).toISOString() : e;
  }, [date, to, startsAt]);

  const chooseCategory = (c: Category) => {
    setCategory(c);
    if (c === "remote") setIsRemote(true);
  };

  const submit = (publish: boolean) =>
    start(async () => {
      setError(null);
      if (!startsAt || !endsAt) return setError("Pick a date and a start and end time.");
      if (!isRemote && (place.lat == null || place.lng == null)) return setError("Add a map pin for the slot, or mark it as remote.");
      const res = await createSlot({
        title,
        category,
        startsAt,
        endsAt,
        pay,
        seats,
        isRemote,
        lat: place.lat,
        lng: place.lng,
        addressText: place.addressText,
        areaText: isRemote ? "" : place.areaText,
        city: place.city,
        description,
        reportNote,
        bookingMode: mode,
        policy,
        publish,
      });
      if (!res.ok) {
        if (res.code === "AUTH_REQUIRED") return openGate({ action: "post", next: "/post" });
        return setError(res.message);
      }
      toast(publish ? "Your slot is live." : "Saved as a draft.");
      router.push(`/my-slots?view=posted&slot=${res.data?.id}`);
      router.refresh();
    });

  const preview = startsAt && endsAt;

  return (
    <>
      <section className="panel">
        <form
          onSubmit={(e) => {
            e.preventDefault();
            submit(true);
          }}
        >
          <fieldset disabled={disabled || pending} className="fieldset">
            <h1 className="m-title" style={{ marginTop: 0, marginBottom: 18 }}>
              Post a slot
            </h1>
            <div className="field">
              <label htmlFor="p-title">What do you need done?</label>
              <input
                id="p-title"
                className="input"
                placeholder="Help me run a stall at the flea market"
                minLength={4}
                maxLength={120}
                required
                value={title}
                onChange={(e) => setTitle(e.target.value)}
              />
            </div>
            <div className="field">
              <span className="lab" id="p-kind">
                Kind of work
              </span>
              <div className="catpick" role="group" aria-labelledby="p-kind">
                {CATEGORIES.map((c) => (
                  <button type="button" key={c} className={`chip dot c-${c}`} aria-pressed={category === c} onClick={() => chooseCategory(c)}>
                    {CATEGORY_SHORT[c]}
                  </button>
                ))}
              </div>
            </div>
            <div className="row3">
              <div className="field">
                <label htmlFor="p-date">Date</label>
                <input id="p-date" className="input" type="date" required min={istDateKey(new Date())} value={date} onChange={(e) => setDate(e.target.value)} />
              </div>
              <div className="field">
                <label htmlFor="p-from">From</label>
                <input id="p-from" className="input" type="time" required step={900} value={from} onChange={(e) => setFrom(e.target.value)} />
              </div>
              <div className="field">
                <label htmlFor="p-to">To</label>
                <input id="p-to" className="input" type="time" required step={900} value={to} onChange={(e) => setTo(e.target.value)} />
              </div>
            </div>
            <p className="hint" style={{ marginTop: -8, marginBottom: 14 }}>
              Times are in IST.{startsAt && endsAt ? ` ${durationLabel(startsAt, endsAt)}.` : ""}
            </p>
            <div className="row2">
              <div className="field">
                <span className="lab" id="p-seats">
                  People
                </span>
                <div className="stepper" role="group" aria-labelledby="p-seats">
                  <button type="button" aria-label="Fewer" onClick={() => setSeats((n) => Math.max(1, n - 1))}>
                    −
                  </button>
                  <input aria-label="Number of people" inputMode="numeric" value={seats} onChange={(e) => setSeats(Math.min(200, Math.max(1, Number(e.target.value.replace(/\D/g, "")) || 1)))} />
                  <button type="button" aria-label="More" onClick={() => setSeats((n) => Math.min(200, n + 1))}>
                    +
                  </button>
                </div>
              </div>
              <div className="field">
                <label htmlFor="p-pay">Pay each</label>
                <div className="phonein" style={{ height: 46 }}>
                  <span>₹</span>
                  <input id="p-pay" inputMode="numeric" value={pay || ""} placeholder="0" onChange={(e) => setPay(Math.min(100000, Number(e.target.value.replace(/\D/g, "")) || 0))} />
                </div>
              </div>
            </div>
            <div className="field">
              <span className="lab" id="p-policy">
                Who can book
              </span>
              <div className="seg full" role="group" aria-labelledby="p-policy">
                <button type="button" aria-pressed={policy === "anyone_verified"} onClick={() => setPolicy("anyone_verified")}>
                  Anyone
                </button>
                <button type="button" aria-pressed={policy === "women_only"} onClick={() => setPolicy("women_only")}>
                  Women only
                </button>
                <button type="button" aria-pressed={policy === "saved_only"} onClick={() => setPolicy("saved_only")}>
                  Saved
                </button>
              </div>
            </div>
            <div className="field">
              <span className="lab" id="p-mode">
                How people join
              </span>
              <div className="seg full" role="group" aria-labelledby="p-mode">
                <button type="button" aria-pressed={mode === "instant"} onClick={() => setMode("instant")}>
                  Instant booking
                </button>
                <button type="button" aria-pressed={mode === "approve"} onClick={() => setMode("approve")}>
                  I confirm each person
                </button>
              </div>
            </div>

            <button type="button" className="safety" style={{ margin: "4px 0 16px" }} role="switch" aria-checked={isRemote} onClick={() => setIsRemote(!isRemote)}>
              <span className="toggle" aria-checked={isRemote} />
              <span>
                <b>Remote slot</b>
                <small>Done from home, so no location needed.</small>
              </span>
            </button>
            {!isRemote ? (
              <LocationInput value={place} onChange={setPlace} />
            ) : (
              <div className="field">
                <label htmlFor="p-city">City (optional)</label>
                <input id="p-city" className="input" maxLength={80} value={place.city} onChange={(e) => setPlace({ ...place, city: e.target.value })} />
              </div>
            )}

            <div className="field">
              <label htmlFor="p-desc">What they&apos;ll do</label>
              <textarea id="p-desc" className="input" maxLength={2000} placeholder="Hand out 400 flyers near the signal. T-shirt provided." value={description} onChange={(e) => setDescription(e.target.value)} />
            </div>
            {!isRemote ? (
              <div className="field">
                <label htmlFor="p-report">Where to report (confirmed people only)</label>
                <input id="p-report" className="input" maxLength={300} placeholder="Café counter, 9:45 AM. Ask for Arjun." value={reportNote} onChange={(e) => setReportNote(e.target.value)} />
              </div>
            ) : null}

            {error ? (
              <p className="err" role="alert" style={{ marginBottom: 12 }}>
                {error}
              </p>
            ) : null}
            <div className="foot-actions">
              <button className="btn btn-yellow" style={{ flex: 1, height: 52, fontSize: 16 }}>
                {pending ? "Posting…" : "Post slot"}
              </button>
              <button type="button" className="btn btn-ghost" style={{ height: 52 }} onClick={() => submit(false)}>
                Save draft
              </button>
            </div>
          </fieldset>
        </form>
      </section>
      <aside aria-label="Preview">
        {notice}
        <div className="panel">
          <div className="section-title" style={{ marginBottom: 10 }}>
            <h3 style={{ fontSize: 17 }}>Live preview</h3>
            <span className="muted">How it shows in Explore</span>
          </div>
          <div className="preview">
            {preview ? <Board category={category} startsAt={startsAt} endsAt={endsAt} day /> : <span className={`board c-${category}`}>PICK A TIME</span>}
            <div style={{ minWidth: 0 }}>
              <b style={{ fontSize: 15, lineHeight: 1.3, display: "block", overflowWrap: "anywhere" }}>{title || "Your slot title"}</b>
              <span className="muted" style={{ fontSize: 13 }}>
                {inr(pay)} · {seats} spot{seats === 1 ? "" : "s"} · {isRemote ? "remote" : place.areaText || place.city || "your area"}
              </span>
            </div>
          </div>
          {preview ? (
            <div style={{ marginTop: 16 }}>
              <Board category={category} startsAt={startsAt} endsAt={endsAt} size="lg" day />
              <p className="muted" style={{ marginTop: 10, fontSize: 14 }}>
                {posterName ? `Posted by ${posterName}. ` : ""}
                {mode === "instant" ? "People book a seat instantly." : "You confirm each person."}{" "}
                {policy === "women_only" ? "Only women can book." : policy === "saved_only" ? "Only your saved workers can book." : "Anyone verified can book."}
              </p>
            </div>
          ) : null}
        </div>
        <div className="notice info">
          <Icon name="shield" />
          <span>The exact address and reporting note are shared only with people you confirm.</span>
        </div>
      </aside>
    </>
  );
}
