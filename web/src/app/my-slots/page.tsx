import type { Metadata } from "next";
import Link from "next/link";
import { getViewer, avatarUrl } from "@/lib/session";
import { getSupabaseConfig } from "@/lib/env";
import { Icon } from "@/components/icons";
import { Avatar, Board, LoadError, NotConfigured, SeatFill, ShowUpRate, Verified } from "@/components/ui";
import { SignInForm } from "@/components/sign-in-form";
import { ActButton } from "@/components/act-button";
import { LiveApplicants, type RealtimeAuth } from "@/components/live";
import { PostSlotButton } from "@/components/slot-actions";
import { cancelSlot, confirmApplicant, declineApplicant, toggleSavedWorker, withdrawApplication } from "@/app/actions";
import { POLICY_LABEL, type Category } from "@/lib/categories";
import { errorCode, friendly } from "@/lib/errors";
import { inr, msUntil, shortDate, shortName } from "@/lib/format";
import type { Enums, SlotDetails } from "@/lib/database.types";
import { AttendanceControls } from "./attendance";
import { ReviewForm } from "./review-form";

export const metadata: Metadata = { title: "My nest" };

type SP = Record<string, string | string[] | undefined>;
const one = (v: string | string[] | undefined) => (Array.isArray(v) ? v[0] : v);

type SlotLite = {
  id: string;
  title: string;
  category: Category;
  starts_at: string;
  ends_at: string;
  is_remote: boolean;
  area_text: string | null;
  city: string | null;
  pay_per_person: number;
  seats: number;
  status: Enums<"slot_status">;
  booking_mode: Enums<"booking_mode">;
  policy: Enums<"booking_policy">;
};
type PosterLite = { id: string; display_name: string; is_business: boolean };

const SLOT_COLS = "id, title, category, starts_at, ends_at, is_remote, area_text, city, pay_per_person, seats, status, booking_mode, policy";

const MY_STATUS: Record<string, { text: string; tone: string; icon?: boolean }> = {
  confirmed: { text: "Booked", tone: "ok", icon: true },
  applied: { text: "Waiting", tone: "warn" },
  waitlisted: { text: "Waitlist", tone: "warn" },
  completed: { text: "Done", tone: "ok", icon: true },
  declined: { text: "Not picked", tone: "muted" },
  withdrawn: { text: "Cancelled", tone: "muted" },
  late_cancel: { text: "Late cancel", tone: "bad" },
  no_show: { text: "Missed", tone: "bad" },
};

export default async function MySlotsPage({ searchParams }: PageProps<"/my-slots">) {
  const sp: SP = await searchParams;
  const viewer = await getViewer();
  if (!viewer.configured) {
    return (
      <>
        <div className="ms-head">
          <h1>My nest</h1>
        </div>
        <div className="ms-grid" style={{ gridTemplateColumns: "minmax(0,1fr)" }}>
          <NotConfigured what="My nest" />
        </div>
      </>
    );
  }
  if (!viewer.user) {
    return (
      <div className="narrow">
        <div className="panel">
          <h1 className="m-title">Your slots live here</h1>
          <p className="muted" style={{ marginBottom: 16 }}>
            Sign in to see the slots you&apos;ve booked and the ones you&apos;ve posted, with their applicants.
          </p>
          <SignInForm next="/my-slots" showName />
        </div>
      </div>
    );
  }

  const sb = viewer.supabase;
  const uid = viewer.user.id;
  const { data: countsRows } = await sb.rpc("my_slot_counts");
  const counts = countsRows?.[0] ?? { applied_upcoming: 0, posted_upcoming: 0, new_applicants: 0, is_business: false };
  const isBusiness = Boolean(viewer.profile?.is_business ?? counts.is_business);
  const showToggle = !isBusiness && counts.applied_upcoming > 0 && counts.posted_upcoming > 0;

  const viewParam = one(sp.view);
  const view: "applied" | "posted" = isBusiness
    ? "posted"
    : viewParam === "applied" || viewParam === "posted"
      ? viewParam
      : counts.posted_upcoming > 0 && (counts.new_applicants > 0 || counts.applied_upcoming === 0)
        ? "posted"
        : "applied";
  const time: "upcoming" | "past" = one(sp.time) === "past" ? "past" : "upcoming";
  const selected = one(sp.slot) ?? null;
  const href = (patch: Record<string, string | null>) => {
    const p = new URLSearchParams();
    const m = { view, time, slot: selected, tab: one(sp.tab) ?? null, ...patch };
    for (const [k, v] of Object.entries(m)) if (v) p.set(k, v);
    return `/my-slots?${p.toString()}`;
  };

  const head = (
    <div className="ms-head">
      <h1>My nest</h1>
      {showToggle ? (
        <div className="seg" role="group" aria-label="View">
          <Link href={href({ view: "applied", slot: null, tab: null })} aria-current={view === "applied" ? "true" : undefined}>
            Going <span className="n">{counts.applied_upcoming}</span>
          </Link>
          <Link href={href({ view: "posted", slot: null, tab: null })} aria-current={view === "posted" ? "true" : undefined}>
            Hosting <span className="n">{counts.posted_upcoming}</span>
          </Link>
        </div>
      ) : null}
      {view === "posted" && counts.new_applicants > 0 ? (
        <span className="muted" style={{ fontSize: 14 }}>
          {counts.new_applicants} new applicant{counts.new_applicants === 1 ? "" : "s"} on slots you&apos;re hosting
        </span>
      ) : null}
      <div className="right">
        <div className="seg" role="group" aria-label="Time">
          <Link href={href({ time: "upcoming", slot: null })} aria-current={time === "upcoming" ? "true" : undefined}>
            Upcoming
          </Link>
          <Link href={href({ time: "past", slot: null })} aria-current={time === "past" ? "true" : undefined}>
            Past
          </Link>
        </div>
      </div>
    </div>
  );

  const nowIso = new Date().toISOString();

  // ------------------------------------------------------------ Going (applied)
  if (view === "applied") {
    let q = sb
      .from("applications")
      .select(`id, status, seat_no, waitlist_pos, payment_status, created_at, slot:slots!inner(${SLOT_COLS}, poster_id, poster:profiles!slots_poster_id_fkey(id, display_name, is_business))`)
      .eq("applicant_id", uid);
    q = time === "upcoming" ? q.gt("slot.ends_at", nowIso) : q.lte("slot.ends_at", nowIso);
    const { data, error } = await q.limit(100);
    type AppRow = {
      id: string;
      status: Enums<"application_status">;
      seat_no: number | null;
      waitlist_pos: number | null;
      payment_status: Enums<"payment_status">;
      slot: SlotLite & { poster_id: string; poster: PosterLite | null };
    };
    const rows = ((data ?? []) as unknown as AppRow[]).sort((a, b) =>
      time === "upcoming" ? a.slot.starts_at.localeCompare(b.slot.starts_at) : b.slot.starts_at.localeCompare(a.slot.starts_at),
    );
    const sel = rows.find((r) => r.slot.id === selected) ?? rows[0];

    return (
      <>
        {head}
        <div className="ms-grid">
          <div className="mylist">
            {error ? <LoadError message={friendly(errorCode(error))} /> : null}
            {counts.posted_upcoming > 0 && counts.new_applicants > 0 ? (
              <div className="notice info">
                <Icon name="users" />
                <span>
                  {counts.new_applicants} new applicant{counts.new_applicants === 1 ? "" : "s"} on slots you&apos;re hosting.{" "}
                  <Link href={href({ view: "posted", slot: null })} className="link">
                    Review
                  </Link>
                </span>
              </div>
            ) : null}
            {rows.length === 0 && !error ? (
              <div className="panel empty">
                <h3>{time === "upcoming" ? "No booked slots yet" : "Nothing in your history yet"}</h3>
                <p>{time === "upcoming" ? "Find a weekend or evening slot near you and book it in one tap." : "Slots you've worked show up here."}</p>
                <Link href="/" className="btn btn-primary" style={{ marginTop: 14 }}>
                  Explore slots
                </Link>
              </div>
            ) : null}
            {rows.map((r) => {
              const st = MY_STATUS[r.status];
              const poster = r.slot.poster ? shortName(r.slot.poster.display_name, r.slot.poster.is_business) : "";
              const dim = ["declined", "withdrawn", "late_cancel", "no_show"].includes(r.status);
              return (
                <Link key={r.id} href={href({ slot: r.slot.id })} className={`mine${sel?.id === r.id ? " is-selected" : ""}${dim ? " dim" : ""}`}>
                  <Board category={r.slot.category} startsAt={r.slot.starts_at} endsAt={r.slot.ends_at} day />
                  <div className="grow">
                    <b>{r.slot.title}</b>
                    <small>
                      {shortDate(r.slot.starts_at)} · {poster} · {inr(r.slot.pay_per_person)}
                      {r.slot.is_remote ? " · remote" : ""}
                    </small>
                  </div>
                  <div className="side">
                    <span className={`tag ${st?.tone ?? "muted"}`}>
                      {st?.icon ? <Icon name="check" /> : null}
                      {st?.text ?? r.status}
                    </span>
                  </div>
                </Link>
              );
            })}
            {!isBusiness && counts.posted_upcoming === 0 ? (
              <PostSlotButton className="btn btn-ghost" label="Post a slot of your own" />
            ) : null}
          </div>
          <section className="panel" aria-label="Booking details">
            {sel ? (
              <AppliedDetail row={sel} />
            ) : (
              <div className="empty">
                <span className="board lg c-promo">YOUR NEXT SLOT</span>
                <p style={{ marginTop: 14 }}>Pick a slot on the left to see its details.</p>
              </div>
            )}
          </section>
        </div>
      </>
    );
  }

  // ------------------------------------------------------------ Posted
  let pq = sb.from("slots").select(`${SLOT_COLS}, applications(id, status)`).eq("poster_id", uid);
  pq =
    time === "upcoming"
      ? pq.gt("ends_at", nowIso).in("status", ["draft", "open", "full", "locked"])
      : pq.or(`ends_at.lte.${nowIso},status.in.(completed,cancelled)`);
  const { data: posted, error: postedErr } = await pq.order("starts_at", { ascending: time === "upcoming" }).limit(100);
  type PostedRow = SlotLite & { applications: { id: string; status: Enums<"application_status"> }[] };
  const postedRows = (posted ?? []) as unknown as PostedRow[];
  const sel = postedRows.find((r) => r.id === selected) ?? postedRows[0];

  let auth: RealtimeAuth = null;
  const cfg = getSupabaseConfig();
  if (cfg && sel) {
    const { data: s } = await sb.auth.getSession();
    if (s.session) auth = { url: cfg.url, anonKey: cfg.anonKey, accessToken: s.session.access_token };
  }

  return (
    <>
      {head}
      <div className="ms-grid">
        <div className="mylist">
          {postedErr ? <LoadError message={friendly(errorCode(postedErr))} /> : null}
          {postedRows.length === 0 && !postedErr ? (
            <div className="panel empty">
              <h3>{time === "upcoming" ? "You haven't posted a slot yet" : "No past posts"}</h3>
              <p>Need someone for just this Sunday, or a 3-hour slot? Post it and people nearby can book instantly.</p>
            </div>
          ) : null}
          {postedRows.map((r) => {
            const confirmed = r.applications.filter((a) => a.status === "confirmed" || a.status === "completed").length;
            const fresh = r.applications.filter((a) => a.status === "applied").length;
            const waiting = r.applications.filter((a) => a.status === "waitlisted").length;
            return (
              <Link key={r.id} href={href({ slot: r.id, tab: null })} className={`mine${sel?.id === r.id ? " is-selected" : ""}${r.status === "cancelled" ? " dim" : ""}`}>
                <Board category={r.category} startsAt={r.starts_at} endsAt={r.ends_at} day />
                <div className="grow">
                  <b>{r.title}</b>
                  <small>
                    {r.status === "draft"
                      ? "Draft · not visible yet"
                      : r.status === "cancelled"
                        ? "Cancelled"
                        : `${confirmed} of ${r.seats} confirmed${fresh ? ` · ${fresh} new` : ""}${waiting ? ` · ${waiting} waiting` : ""}${r.is_remote ? " · remote" : ""}`}
                  </small>
                </div>
                <div className="side">
                  <SeatFill seats={r.seats} taken={confirmed} small />
                </div>
              </Link>
            );
          })}
          {showToggle || (!isBusiness && counts.applied_upcoming > 0) ? (
            <div className="notice info" style={{ marginTop: 6 }}>
              <Icon name="cal" />
              <span>
                You&apos;re also booked for {counts.applied_upcoming} slot{counts.applied_upcoming === 1 ? "" : "s"}. Switch to{" "}
                <Link href={href({ view: "applied", slot: null })} className="link">
                  Going
                </Link>{" "}
                to see them.
              </span>
            </div>
          ) : null}
          <PostSlotButton className="btn btn-ghost" label={postedRows.length ? "Post another slot" : "Post a slot"} />
        </div>
        <section className="panel" aria-label="Applicants">
          {sel ? (
            <PostedDetail slot={sel} tab={one(sp.tab)} hrefTab={(t) => href({ slot: sel.id, tab: t })} auth={auth} />
          ) : (
            <div className="empty">
              <span className="board lg c-events">YOUR FIRST POST</span>
              <p style={{ marginTop: 14 }}>Slots you&apos;re hosting and their applicants will show here.</p>
            </div>
          )}
        </section>
      </div>
    </>
  );
}

// ------------------------------------------------------------------ Applied detail

async function AppliedDetail({
  row,
}: {
  row: {
    id: string;
    status: Enums<"application_status">;
    seat_no: number | null;
    waitlist_pos: number | null;
    payment_status: Enums<"payment_status">;
    slot: SlotLite & { poster_id: string; poster: PosterLite | null };
  };
}) {
  const viewer = await getViewer();
  if (!viewer.configured) return null;
  const { data } = await viewer.supabase.rpc("slot_details", { p_slot_id: row.slot.id });
  const d = (data as unknown as SlotDetails | null) ?? null;
  const s = row.slot;
  const started = new Date(s.starts_at) <= new Date();
  const lateWindow = msUntil(s.starts_at) < 18 * 3600 * 1000;
  const st = MY_STATUS[row.status];
  const poster = s.poster ? shortName(s.poster.display_name, s.poster.is_business) : "the poster";

  return (
    <>
      <div className="slothead">
        <Board category={s.category} startsAt={s.starts_at} endsAt={s.ends_at} size="lg" day />
        <div style={{ flex: 1, minWidth: 0 }}>
          <h2 style={{ font: "700 21px/1.2 var(--ui)" }}>{s.title}</h2>
          <div className="meta">
            <span>
              <Icon name={s.is_remote ? "globe" : "pin"} />
              {s.is_remote ? "Remote" : d?.address_text || [s.area_text, s.city].filter(Boolean).join(", ")}
            </span>
            <span>{inr(s.pay_per_person)}</span>
            <span>{shortDate(s.starts_at)}</span>
          </div>
        </div>
        <span className={`tag ${st?.tone ?? "muted"}`} style={{ fontSize: 14, padding: "6px 12px" }}>
          {st?.text ?? row.status}
          {row.status === "confirmed" && row.seat_no ? ` · seat ${row.seat_no}` : ""}
          {row.status === "waitlisted" && row.waitlist_pos ? ` · #${row.waitlist_pos}` : ""}
        </span>
      </div>
      <dl className="kv">
        <dt>Posted by</dt>
        <dd>
          <Link className="link" href={`/u/${s.poster_id}`}>
            {poster}
          </Link>
        </dd>
        {d?.report_note ? (
          <>
            <dt>Report to</dt>
            <dd>{d.report_note}</dd>
          </>
        ) : null}
        {d?.description ? (
          <>
            <dt>You&apos;ll do</dt>
            <dd style={{ whiteSpace: "pre-line" }}>{d.description}</dd>
          </>
        ) : null}
        {row.status === "completed" ? (
          <>
            <dt>Payment</dt>
            <dd>{row.payment_status === "paid_upi" ? "UPI received" : row.payment_status === "paid_cash" ? "Cash received" : "Awaiting payment"}</dd>
          </>
        ) : null}
      </dl>
      {row.status === "confirmed" && !s.is_remote && !d?.address_text ? (
        <p className="hint">The exact address appears here once you&apos;re confirmed.</p>
      ) : null}
      <div className="foot-actions" style={{ marginTop: 8 }}>
        <Link href={`/messages?t=${row.id}`} className="btn btn-ghost">
          <Icon name="msg" />
          Message {poster}
        </Link>
        {["applied", "confirmed", "waitlisted"].includes(row.status) && !started ? (
          <ActButton
            action={withdrawApplication.bind(null, row.id)}
            confirm={
              row.status === "confirmed" && lateWindow
                ? "This slot starts within 18 hours. Cancelling now counts as a late cancel and lowers your show-up rate. Cancel anyway?"
                : "Cancel your booking for this slot?"
            }
            okText="Cancelled."
            className="btn btn-ghost"
          >
            {row.status === "confirmed" ? "Cancel booking" : "Withdraw"}
          </ActButton>
        ) : null}
        {row.status === "completed" && s.poster ? <ReviewForm slotId={s.id} subjectId={s.poster_id} subjectName={poster} /> : null}
        <Link className="btn btn-ghost" href={`/?slot=${s.id}`}>
          Open in Explore
        </Link>
      </div>
      {row.status === "confirmed" && lateWindow && !started ? (
        <div className="notice" style={{ marginTop: 14 }}>
          <Icon name="alert" />
          <span>Less than 18 hours to go. Cancelling now counts against your show-up rate.</span>
        </div>
      ) : null}
    </>
  );
}

// ------------------------------------------------------------------ Posted detail

async function PostedDetail({
  slot,
  tab,
  hrefTab,
  auth,
}: {
  slot: SlotLite;
  tab: string | undefined;
  hrefTab: (t: string) => string;
  auth: RealtimeAuth;
}) {
  const viewer = await getViewer();
  if (!viewer.configured || !viewer.user) return null;
  const sb = viewer.supabase;
  const uid = viewer.user.id;

  const [{ data: apps, error }, { data: saved }, { data: details }] = await Promise.all([
    sb
      .from("applications")
      .select(
        "id, status, seat_no, waitlist_pos, note, payment_status, created_at, applicant:profiles!applications_applicant_id_fkey(id, display_name, is_business, home_area, id_verified, avatar_path, skills, created_at)",
      )
      .eq("slot_id", slot.id),
    sb.from("saved_workers").select("worker_id, worker:profiles!saved_workers_worker_id_fkey(id, display_name, home_area, id_verified, avatar_path, skills, created_at)").eq("poster_id", uid),
    sb.rpc("slot_details", { p_slot_id: slot.id }),
  ]);
  type Person = { id: string; display_name: string; is_business?: boolean; home_area: string | null; id_verified: boolean; avatar_path: string | null; skills: string[]; created_at: string };
  type App = {
    id: string;
    status: Enums<"application_status">;
    seat_no: number | null;
    waitlist_pos: number | null;
    note: string | null;
    payment_status: Enums<"payment_status">;
    applicant: Person | null;
  };
  const list = ((apps ?? []) as unknown as App[]).filter((a) => a.applicant);
  const savedRows = ((saved ?? []) as unknown as { worker_id: string; worker: Person | null }[]).filter((s) => s.worker);
  const savedIds = new Set(savedRows.map((s) => s.worker_id));
  const d = details as unknown as SlotDetails | null;

  // Show-up rate per person, for sorting and the bar.
  const people = new Map<string, Person>();
  for (const a of list) people.set(a.applicant!.id, a.applicant!);
  const appliedIds = new Set(people.keys());
  const suggested = savedRows.filter((s) => !appliedIds.has(s.worker_id)).map((s) => s.worker!);
  for (const p of suggested) people.set(p.id, p);
  const statsEntries = await Promise.all(
    [...people.keys()].map(async (id) => {
      const { data } = await sb.rpc("profile_stats", { p_user_id: id });
      return [id, data?.[0] ?? null] as const;
    }),
  );
  const stats = new Map(statsEntries);
  const rate = (id: string) => stats.get(id)?.show_up_rate ?? -1;
  const byRate = <T,>(arr: T[], id: (x: T) => string) => [...arr].sort((a, b) => rate(id(b)) - rate(id(a)) || (stats.get(id(b))?.slots_done ?? 0) - (stats.get(id(a))?.slots_done ?? 0));

  const appliedTab = byRate(list.filter((a) => a.status === "applied" || a.status === "waitlisted"), (a) => a.applicant!.id);
  const confirmedTab = byRate(list.filter((a) => ["confirmed", "completed", "no_show"].includes(a.status)), (a) => a.applicant!.id);
  const suggestedTab = byRate(suggested, (p) => p.id);
  const filled = list.filter((a) => a.status === "confirmed" || a.status === "completed").length;
  const started = new Date(slot.starts_at) <= new Date();
  const closed = ["completed", "cancelled"].includes(slot.status);
  const active: "applied" | "confirmed" | "suggested" =
    tab === "confirmed" || tab === "suggested" || tab === "applied" ? tab : started || appliedTab.length === 0 ? "confirmed" : "applied";

  const personCell = (p: Person) => {
    const st = stats.get(p.id);
    const sub = [p.home_area, st?.slots_done ? `${st.slots_done} done` : "New on SpareBirds", p.skills?.slice(0, 2).join(", ")].filter(Boolean).join(" · ");
    return (
      <Link className="person" href={`/u/${p.id}`}>
        <Avatar id={p.id} name={p.display_name} src={avatarUrl(p.avatar_path)} />
        <div>
          <b>
            {shortName(p.display_name)} {p.id_verified ? <Verified label="" /> : null}
            {savedIds.has(p.id) ? <span className="tag biz" style={{ marginLeft: 6 }}>Regular</span> : null}
          </b>
          <small>{sub}</small>
        </div>
      </Link>
    );
  };

  const statCells = (id: string) => {
    const st = stats.get(id);
    return (
      <>
        <td className="c-rate">
          <ShowUpRate rate={st?.show_up_rate ?? null} />
        </td>
        <td className="c-hide">{st?.slots_done ?? 0}</td>
        <td className="c-rating">{st?.rating_avg != null ? `★ ${Number(st.rating_avg).toFixed(1)}` : <span className="muted">n/a</span>}</td>
      </>
    );
  };

  return (
    <>
      <div className="slothead">
        <Board category={slot.category} startsAt={slot.starts_at} endsAt={slot.ends_at} size="lg" day />
        <div style={{ flex: 1, minWidth: 0 }}>
          <h2 style={{ font: "700 21px/1.2 var(--ui)" }}>{slot.title}</h2>
          <div className="meta">
            <span>
              <Icon name={slot.is_remote ? "globe" : "pin"} />
              {slot.is_remote ? "Remote" : d?.address_text || [slot.area_text, slot.city].filter(Boolean).join(", ")}
            </span>
            <span>{inr(slot.pay_per_person)} each</span>
            <span>{POLICY_LABEL[slot.policy]}</span>
            <span>{shortDate(slot.starts_at)}</span>
          </div>
        </div>
        <div>
          <SeatFill seats={slot.seats} taken={filled} />
          <div className="hint" style={{ marginTop: 4 }}>
            {filled} of {slot.seats} confirmed
          </div>
        </div>
      </div>
      {slot.status === "draft" ? (
        <div className="notice" style={{ marginBottom: 12 }}>
          <Icon name="alert" />
          <span>This slot is a draft, so nobody can see it yet. Publishing drafts isn&apos;t in the backend contract yet; post it again to go live.</span>
        </div>
      ) : null}
      {slot.status === "cancelled" ? <div className="notice bad" style={{ marginBottom: 12 }}><Icon name="alert" /><span>You cancelled this slot. Everyone who applied was told.</span></div> : null}
      {started && !closed ? (
        <div className="notice info" style={{ marginBottom: 12 }}>
          <Icon name="check" />
          <span>This slot has started. Mark who showed up in the Confirmed tab; their show-up rate and your spend update from it.</span>
        </div>
      ) : null}

      <div style={{ display: "flex", alignItems: "center", gap: 12, justifyContent: "space-between" }}>
        <div className="tabs" role="tablist" style={{ flex: 1 }}>
          <Link role="tab" aria-selected={active === "applied"} href={hrefTab("applied")}>
            Applied<span className="count">{appliedTab.length}</span>
          </Link>
          <Link role="tab" aria-selected={active === "confirmed"} href={hrefTab("confirmed")}>
            Confirmed<span className="count">{confirmedTab.length}</span>
          </Link>
          <Link role="tab" aria-selected={active === "suggested"} href={hrefTab("suggested")}>
            Suggested<span className="count">{suggestedTab.length}</span>
          </Link>
        </div>
        <LiveApplicants auth={auth} slotId={slot.id} />
      </div>
      {error ? <LoadError message={friendly(errorCode(error))} /> : null}

      <div className="table-wrap" role="tabpanel">
        {active === "applied" ? (
          appliedTab.length ? (
            <table className="applicants">
              <thead>
                <tr>
                  <th>Person</th>
                  <th>
                    Show-up rate <Icon name="sort" className="i" />
                  </th>
                  <th>Slots done</th>
                  <th>Rating</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {appliedTab.map((a) => (
                  <tr key={a.id}>
                    <td className="c-person">
                      {personCell(a.applicant!)}
                      {a.status === "waitlisted" ? <span className="tag warn" style={{ marginTop: 6 }}>Waitlist #{a.waitlist_pos ?? "?"}</span> : null}
                      {a.note ? <p className="hint" style={{ marginTop: 6 }}>&ldquo;{a.note}&rdquo;</p> : null}
                    </td>
                    {statCells(a.applicant!.id)}
                    <td className="c-act">
                      {!started && !closed ? (
                        <div className="rowact">
                          <Link href={`/messages?t=${a.id}`} className="btn btn-ghost btn-sm">
                            Message
                          </Link>
                          <ActButton action={confirmApplicant.bind(null, a.id)} className="btn btn-primary btn-sm" okText={`${shortName(a.applicant!.display_name)} is confirmed.`} pendingText="Confirming…">
                            Confirm
                          </ActButton>
                          <ActButton action={declineApplicant.bind(null, a.id)} className="btn btn-ghost btn-sm" okText="Passed." pendingText="…">
                            Pass
                          </ActButton>
                        </div>
                      ) : null}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <p className="empty">No one is waiting for a decision. New applicants appear here live.</p>
          )
        ) : null}

        {active === "confirmed" ? (
          confirmedTab.length ? (
            <table className="applicants">
              <thead>
                <tr>
                  <th>Person</th>
                  <th>Show-up rate</th>
                  <th>Slots done</th>
                  <th>Rating</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {confirmedTab.map((a) => {
                  const name = shortName(a.applicant!.display_name);
                  return (
                    <tr key={a.id} className="is-confirmed">
                      <td className="c-person">
                        {personCell(a.applicant!)}
                        {a.seat_no ? <span className="hint">Seat {a.seat_no}</span> : null}
                      </td>
                      {statCells(a.applicant!.id)}
                      <td className="c-act">
                        {a.status === "confirmed" && started ? (
                          <AttendanceControls applicationId={a.id} name={name} />
                        ) : a.status === "confirmed" ? (
                          <div className="rowact">
                            <Link href={`/messages?t=${a.id}`} className="btn btn-ghost btn-sm">
                              Message
                            </Link>
                            <ActButton
                              action={declineApplicant.bind(null, a.id)}
                              className="btn btn-ghost btn-sm"
                              confirm={`Remove ${name} from this slot? They'll be told.`}
                              okText={`${name} removed.`}
                            >
                              Remove
                            </ActButton>
                          </div>
                        ) : (
                          <div className="rowact">
                            <span className={`tag ${a.status === "completed" ? "ok" : "bad"}`}>
                              {a.status === "completed"
                                ? a.payment_status === "paid_upi"
                                  ? "Done · UPI"
                                  : a.payment_status === "paid_cash"
                                    ? "Done · cash"
                                    : "Done · unpaid"
                                : "No-show"}
                            </span>
                            {a.status === "completed" ? <ReviewForm slotId={slot.id} subjectId={a.applicant!.id} subjectName={name} /> : null}
                            <ActButton
                              action={toggleSavedWorker.bind(null, a.applicant!.id, !savedIds.has(a.applicant!.id))}
                              className="btn btn-ghost btn-sm"
                              okText={savedIds.has(a.applicant!.id) ? "Removed from regulars." : `${name} saved as a regular.`}
                            >
                              {savedIds.has(a.applicant!.id) ? "Unsave" : "Save as regular"}
                            </ActButton>
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          ) : (
            <p className="empty">Nobody confirmed yet.{slot.booking_mode === "instant" ? " People who book instantly land here." : ""}</p>
          )
        ) : null}

        {active === "suggested" ? (
          suggestedTab.length ? (
            <>
              <p className="hint" style={{ margin: "10px 0" }}>Your regulars who haven&apos;t applied yet. Share the slot with them on WhatsApp.</p>
              <table className="applicants">
                <tbody>
                  {suggestedTab.map((p) => (
                    <tr key={p.id}>
                      <td className="c-person">{personCell(p)}</td>
                      {statCells(p.id)}
                      <td className="c-act" />
                    </tr>
                  ))}
                </tbody>
              </table>
            </>
          ) : (
            <p className="empty">Save people as regulars after a slot and they&apos;ll be suggested for your next one.</p>
          )
        ) : null}
      </div>

      {!closed && !started ? (
        <div className="foot-actions">
          <ActButton
            action={cancelSlot.bind(null, slot.id)}
            className="btn btn-danger btn-sm"
            confirm="Cancel this slot? Everyone who applied will be told."
            okText="Slot cancelled."
          >
            Cancel slot
          </ActButton>
        </div>
      ) : null}
    </>
  );
}
