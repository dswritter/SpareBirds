import type { Metadata } from "next";
import Link from "next/link";
import { getViewer, avatarUrl } from "@/lib/session";
import { Icon } from "@/components/icons";
import { Avatar, Board, NotConfigured } from "@/components/ui";
import { SignInForm } from "@/components/sign-in-form";
import { ActButton } from "@/components/act-button";
import { signOut, toggleSavedWorker } from "@/app/actions";
import { boardLabel, inr, istStartOfDay, istWeekdayIndex, shortDate, shortName } from "@/lib/format";
import type { Category } from "@/lib/categories";
import type { Enums } from "@/lib/database.types";
import { EditProfileButton } from "./edit-profile";
import { availabilitySummary, loadReviews, ProfileTop, ReviewList, SetRow, SkillChips, StatsRow } from "./profile-parts";

export const metadata: Metadata = { title: "Profile" };

type Period = "week" | "month" | "all";
const DAY = 86400000;

function periodRange(period: Period, now = new Date()) {
  if (period === "all") return { from: new Date("2020-01-01T00:00:00Z"), to: new Date(now.getTime() + 365 * DAY), label: "All time" };
  const today = istStartOfDay(now);
  if (period === "week") {
    const monday = new Date(today.getTime() - istWeekdayIndex(now) * DAY);
    return { from: monday, to: new Date(monday.getTime() + 7 * DAY), label: "This week" };
  }
  // Month in IST: shift by +5:30, take the calendar month, shift back.
  const shifted = new Date(now.getTime() + 330 * 60000);
  const from = new Date(Date.UTC(shifted.getUTCFullYear(), shifted.getUTCMonth(), 1) - 330 * 60000);
  const to = new Date(Date.UTC(shifted.getUTCFullYear(), shifted.getUTCMonth() + 1, 1) - 330 * 60000);
  const label = new Intl.DateTimeFormat("en-IN", { month: "long", timeZone: "Asia/Kolkata" }).format(now);
  return { from, to, label };
}

type SlotMini = { id: string; title: string; category: Category; starts_at: string; ends_at: string; pay_per_person: number; poster?: { display_name: string; is_business: boolean; business_name: string | null } | null };

export default async function ProfilePage({ searchParams }: PageProps<"/profile">) {
  const sp = await searchParams;
  const periodParam = Array.isArray(sp.period) ? sp.period[0] : sp.period;
  const period: Period = periodParam === "week" || periodParam === "all" ? periodParam : "month";
  const viewer = await getViewer();

  if (!viewer.configured) {
    return (
      <div className="pf-grid">
        <div className="pf-card">
          <div className="pf-top">
            <span className="avatar" aria-hidden="true">
              <Icon name="user" />
            </span>
            <div>
              <h1>Your profile</h1>
              <p>Show-up rate, earnings and reviews</p>
            </div>
          </div>
        </div>
        <div className="pf-right">
          <NotConfigured what="Your profile" />
        </div>
      </div>
    );
  }
  if (!viewer.user || !viewer.profile) {
    return (
      <div className="narrow">
        <div className="panel">
          <h1 className="m-title">Your profile</h1>
          <p className="muted" style={{ marginBottom: 16 }}>
            Sign in to see your show-up rate, earnings and what people say about you.
          </p>
          <SignInForm next="/profile" showName />
        </div>
      </div>
    );
  }

  const sb = viewer.supabase;
  const uid = viewer.user.id;
  const p = viewer.profile;
  const range = periodRange(period);
  const now = new Date();
  const monday = new Date(istStartOfDay(now).getTime() - istWeekdayIndex(now) * DAY);
  const weekStarts = Array.from({ length: 8 }, (_, i) => new Date(monday.getTime() - (7 - i) * 7 * DAY));

  const [statsRes, earnRes, weeklyRes, prefsRes, reviews, savedRes, historyRes, payoutsRes] = await Promise.all([
    sb.rpc("profile_stats", { p_user_id: uid }),
    sb.rpc("my_earnings", { p_from: range.from.toISOString(), p_to: range.to.toISOString() }),
    Promise.all(
      weekStarts.map((w) => sb.rpc("my_earnings", { p_from: w.toISOString(), p_to: new Date(w.getTime() + 7 * DAY).toISOString() })),
    ),
    sb.from("preferences").select("scope, radius_km, availability, include_remote, city").maybeSingle(),
    loadReviews(sb, uid),
    sb.from("saved_workers").select("worker_id, created_at, worker:profiles!saved_workers_worker_id_fkey(id, display_name, home_area, avatar_path)").eq("poster_id", uid).order("created_at", { ascending: false }),
    sb
      .from("applications")
      .select("id, status, payment_status, completed_at, slot:slots!inner(id, title, category, starts_at, ends_at, pay_per_person, poster:profiles!slots_poster_id_fkey(display_name, is_business, business_name))")
      .eq("applicant_id", uid)
      .in("status", ["completed", "no_show", "late_cancel"])
      .limit(60),
    sb
      .from("slots")
      .select("id, title, category, starts_at, ends_at, pay_per_person, applications(id, status, payment_status, applicant:profiles!applications_applicant_id_fkey(display_name))")
      .eq("poster_id", uid)
      .lt("starts_at", now.toISOString())
      .order("starts_at", { ascending: false })
      .limit(40),
  ]);

  const stats = statsRes.data?.[0] ?? null;
  const earn = earnRes.data?.[0] ?? { earned: 0, earned_slots: 0, awaiting: 0, paid_out: 0, expected: 0 };
  const weekly = weeklyRes.map((r, i) => ({ start: weekStarts[i], value: p.is_business ? (r.data?.[0]?.paid_out ?? 0) : (r.data?.[0]?.earned ?? 0) + (r.data?.[0]?.awaiting ?? 0) }));
  const maxWeek = Math.max(1, ...weekly.map((w) => w.value));
  type Hist = { id: string; status: Enums<"application_status">; payment_status: Enums<"payment_status">; completed_at: string | null; slot: SlotMini };
  const history = ((historyRes.data ?? []) as unknown as Hist[]).sort((a, b) => b.slot.starts_at.localeCompare(a.slot.starts_at));
  type Payout = SlotMini & { applications: { id: string; status: Enums<"application_status">; payment_status: Enums<"payment_status">; applicant: { display_name: string } | null }[] };
  const payouts = ((payoutsRes.data ?? []) as unknown as Payout[]).map((s) => ({ ...s, done: s.applications.filter((a) => a.status === "completed") })).filter((s) => s.done.length);
  type Saved = { worker_id: string; worker: { id: string; display_name: string; home_area: string | null; avatar_path: string | null } | null };
  const regulars = ((savedRes.data ?? []) as unknown as Saved[]).filter((s) => s.worker);
  const prefs = prefsRes.data;

  const allDone = payouts.flatMap((s) => s.done);
  const paidOnTime = allDone.length ? Math.round((100 * allDone.filter((a) => a.payment_status !== "unpaid").length) / allDone.length) : null;

  // Ledger: what I earned and what I paid out, newest first.
  type Line = { key: string; slot: SlotMini; title: string; sub: string; tag: { text: string; tone: string }; amount: number; out: boolean };
  const lines: Line[] = [
    ...history
      .filter((h) => h.status === "completed")
      .map((h) => ({
        key: h.id,
        slot: h.slot,
        title: h.slot.title,
        sub: `${h.slot.poster ? (h.slot.poster.is_business ? (h.slot.poster.business_name ?? h.slot.poster.display_name) : shortName(h.slot.poster.display_name)) : ""} · marked complete ${shortDate(h.completed_at ?? h.slot.starts_at)}`,
        tag:
          h.payment_status === "paid_upi"
            ? { text: "UPI received", tone: "ok" }
            : h.payment_status === "paid_cash"
              ? { text: "Cash received", tone: "ok" }
              : { text: "Awaiting payment", tone: "warn" },
        amount: h.slot.pay_per_person,
        out: false,
      })),
    ...payouts.map((s) => {
      const paid = s.done.filter((a) => a.payment_status !== "unpaid");
      return {
        key: s.id,
        slot: s,
        title: `You paid · ${s.title}`,
        sub: `Your post · ${s.done.length} ${s.done.length === 1 ? "person" : "people"} · ${s.done
          .slice(0, 3)
          .map((a) => (a.applicant ? shortName(a.applicant.display_name) : ""))
          .join(", ")}`,
        tag: paid.length === s.done.length ? { text: "You marked paid", tone: "muted" } : { text: `${s.done.length - paid.length} unpaid`, tone: "warn" },
        amount: paid.length * s.pay_per_person,
        out: true,
      };
    }),
  ]
    .filter((l) => !p.is_business || l.out)
    .sort((a, b) => b.slot.starts_at.localeCompare(a.slot.starts_at))
    .slice(0, 8);

  const periodSeg = (
    <div className="seg" role="group" aria-label="Period">
      {(["week", "month", "all"] as const).map((k) => (
        <Link key={k} href={`/profile?period=${k}`} aria-current={period === k ? "true" : undefined}>
          {k === "week" ? "This week" : k === "month" ? periodRange("month").label : "All time"}
        </Link>
      ))}
    </div>
  );

  const editable = {
    display_name: p.display_name,
    business_name: p.business_name,
    bio: p.bio,
    home_area: p.home_area,
    city: p.city,
    skills: p.skills,
    languages: p.languages,
    is_business: p.is_business,
  };

  const last10 = history.slice(0, 10);

  return (
    <div className="pf-grid">
      <aside className="pf-card">
        <ProfileTop p={p} userId={uid} isSelf />
        <div className="pf-sec">
          <StatsRow stats={stats} isBusiness={p.is_business} extra={{ paidOnTime, regulars: regulars.length }} />
        </div>
        {!p.is_business ? (
          <div className="pf-sec">
            <h5>Last 10 slots</h5>
            {last10.length ? (
              <div className="history" aria-label={`Last ${last10.length} slots: ${last10.filter((h) => h.status === "completed").length} completed, ${last10.filter((h) => h.status !== "completed").length} missed`}>
                {last10.map((h) =>
                  h.status === "completed" ? (
                    <Board key={h.id} category={h.slot.category} startsAt={h.slot.starts_at} endsAt={h.slot.ends_at} day compact />
                  ) : (
                    <span key={h.id} className="miss">
                      {boardLabel(h.slot.starts_at, h.slot.ends_at, { day: true, compact: true })} · {h.status === "late_cancel" ? "late cancel" : "missed"}
                    </span>
                  ),
                )}
              </div>
            ) : (
              <p className="hint">Your completed slots will show here as boards.</p>
            )}
            {stats && stats.no_shows + stats.late_cancels > 0 ? (
              <p className="hint" style={{ marginTop: 8 }}>
                {stats.no_shows + stats.late_cancels} missed or late-cancelled slot{stats.no_shows + stats.late_cancels === 1 ? "" : "s"} so far. Turning up every time brings your rate back up.
              </p>
            ) : null}
          </div>
        ) : null}
        {!p.is_business ? (
          <div className="pf-sec">
            <h5>
              Good at <EditProfileButton profile={editable} />
            </h5>
            <SkillChips p={p} />
          </div>
        ) : null}
        <div className="pf-sec">
          {p.is_business ? (
            <>
              <SetRow icon="store" label="Business details" value={[p.business_name, p.home_area].filter(Boolean).join(" · ")} />
              <div style={{ padding: "0 0 10px" }}>
                <EditProfileButton profile={editable} label="Edit business details" />
              </div>
              <SetRow icon="id" label="Account type" value="Business · posts only" />
            </>
          ) : (
            <>
              <SetRow
                icon="sliders"
                label="Explore preferences"
                value={
                  prefs
                    ? prefs.scope === "remote"
                      ? "Remote only"
                      : `${prefs.scope === "nearby" ? `${prefs.radius_km} km` : (prefs.city ?? "Whole city")}${prefs.include_remote ? " + remote" : ""}`
                    : "Not set"
                }
                href="/onboarding?edit=1"
              />
              <SetRow icon="cal" label="Weekly availability" value={prefs ? availabilitySummary(prefs.availability) : "Not set"} href="/onboarding?edit=1" />
              <SetRow icon="msg" label="Updates" value={viewer.user.phone ? `WhatsApp · +${viewer.user.phone}` : (viewer.user.email ?? "")} />
              <SetRow icon="gear" label="Account" value="Personal" />
            </>
          )}
          <form action={signOut}>
            <button className="setrow" type="submit">
              <Icon name="logout" className="i lead" />
              Sign out
            </button>
          </form>
        </div>
      </aside>

      <div className="pf-right">
        <section className="panel" aria-labelledby="earn-h">
          <div className="section-title">
            <h2 id="earn-h" style={{ font: "700 22px/1.2 var(--ui)" }}>
              {p.is_business ? "Spent on slots" : "Earnings"}
            </h2>
            {periodSeg}
          </div>
          <div className="earn-head">
            {p.is_business ? (
              <div>
                <span className="earn-big">
                  {inr(earn.paid_out)}
                  <small>paid to people on your slots</small>
                </span>
              </div>
            ) : (
              <div>
                <span className="earn-big">
                  {inr(earn.earned)}
                  <small>
                    earned from {earn.earned_slots} slot{earn.earned_slots === 1 ? "" : "s"}
                  </small>
                </span>
              </div>
            )}
            <div className="earn-split">
              {!p.is_business ? (
                <>
                  <div>
                    <b>{inr(earn.paid_out)}</b>
                    <small>Paid out on your posts</small>
                  </div>
                  <div>
                    <b>{inr(earn.expected)}</b>
                    <small>Expected from booked slots</small>
                  </div>
                  {earn.awaiting ? (
                    <div>
                      <b>{inr(earn.awaiting)}</b>
                      <small>Awaiting payment</small>
                    </div>
                  ) : null}
                </>
              ) : (
                <div>
                  <b>{paidOnTime != null ? `${paidOnTime}%` : "–"}</b>
                  <small>Marked paid at the end</small>
                </div>
              )}
            </div>
          </div>
          <div className="weeks" aria-label={`${p.is_business ? "Spend" : "Earnings"} per week, last 8 weeks`}>
            {weekly.map((w, i) => (
              <div key={w.start.toISOString()} className={i === weekly.length - 1 ? "now" : undefined}>
                <b>{w.value ? inr(w.value) : ""}</b>
                <i style={{ height: `${Math.round((w.value / maxWeek) * 78)}%` }} />
                <span>{i === weekly.length - 1 ? "This wk" : new Intl.DateTimeFormat("en-IN", { day: "numeric", month: "short", timeZone: "Asia/Kolkata" }).format(w.start)}</span>
              </div>
            ))}
          </div>
          {lines.length ? (
            <table className="ledger">
              <tbody>
                {lines.map((l) => (
                  <tr key={l.key}>
                    <td>
                      <Board category={l.slot.category} startsAt={l.slot.starts_at} endsAt={l.slot.ends_at} size="sm" day compact />
                    </td>
                    <td>
                      <b>{l.title}</b>
                      <small>{l.sub}</small>
                    </td>
                    <td>
                      <span className={`tag ${l.tag.tone}`}>{l.tag.text}</span>
                    </td>
                    <td className={`amt${l.out ? " out" : ""}`}>
                      {l.out ? "− " : "+ "}
                      {inr(l.amount)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          ) : (
            <p className="hint" style={{ marginTop: 10 }}>
              {p.is_business ? "Spend is recorded when you mark people as completed on your slots." : "Earnings are recorded when a poster marks your slot complete. Pay is settled directly, by cash or UPI."}
            </p>
          )}
        </section>

        {p.is_business ? (
          <div className="pf-2">
            <section className="panel">
              <h2 style={{ font: "700 17px/1.2 var(--ui)", marginBottom: 6 }}>Your regulars</h2>
              {regulars.length ? (
                <div className="regulars">
                  {regulars.map((r) => (
                    <div key={r.worker_id} className="review" style={{ display: "flex", alignItems: "center", gap: 10 }}>
                      <Avatar id={r.worker!.id} name={r.worker!.display_name} size="sm" src={avatarUrl(r.worker!.avatar_path)} href={`/u/${r.worker!.id}`} />
                      <div style={{ flex: 1, minWidth: 0 }}>
                        <b style={{ fontSize: 14.5 }}>{shortName(r.worker!.display_name)}</b>
                        <small className="muted" style={{ display: "block", fontSize: 12.5 }}>
                          {r.worker!.home_area ?? ""}
                        </small>
                      </div>
                      <ActButton action={toggleSavedWorker.bind(null, r.worker_id, false)} className="btn btn-ghost btn-sm" okText="Removed from regulars.">
                        Remove
                      </ActButton>
                    </div>
                  ))}
                  <p className="hint" style={{ marginTop: 10 }}>
                    Offer your next slot to them first: pick &quot;Saved&quot; under who can book.
                  </p>
                </div>
              ) : (
                <p className="muted" style={{ fontSize: 14.5 }}>
                  After a slot, save the people who did well from My nest. They&apos;ll be suggested for your next post.
                </p>
              )}
            </section>
            <ReviewList title="What workers say" rows={reviews.fromHired} empty="Reviews from people who worked your slots appear here." />
          </div>
        ) : (
          <div className="pf-2">
            <ReviewList title="What posters say" rows={reviews.fromPosters} empty="Once you complete a slot, the poster can rate you here." />
            <ReviewList title="What people you hired say" rows={reviews.fromHired} empty="Post a slot and the people you hire can rate you here." />
          </div>
        )}
        {p.is_business && p.bio ? (
          <section className="panel">
            <h2 style={{ font: "700 17px/1.2 var(--ui)", marginBottom: 6 }}>About {p.business_name}</h2>
            <p className="muted" style={{ whiteSpace: "pre-line" }}>{p.bio}</p>
          </section>
        ) : null}
      </div>
    </div>
  );
}
