import Link from "next/link";
import { getViewer, avatarUrl } from "@/lib/session";
import { Icon } from "@/components/icons";
import { Avatar, BizTag, Board, Cat, SeatFill, Verified } from "@/components/ui";
import { BookButton, SaveButton } from "@/components/slot-actions";
import { ActButton } from "@/components/act-button";
import { withdrawApplication } from "@/app/actions";
import { errorCode, friendly } from "@/lib/errors";
import { POLICY_LABEL } from "@/lib/categories";
import { inr, msUntil, shortDate, shortName } from "@/lib/format";
import type { SlotDetails } from "@/lib/database.types";
import { toSummary } from "./slot-card";

const APP_STATUS: Record<string, { text: string; tone: "ok" | "warn" | "muted" | "bad" }> = {
  confirmed: { text: "You're booked", tone: "ok" },
  applied: { text: "Waiting for the poster", tone: "warn" },
  waitlisted: { text: "On the waitlist", tone: "warn" },
  completed: { text: "Completed", tone: "ok" },
  declined: { text: "Not picked this time", tone: "muted" },
  withdrawn: { text: "You cancelled", tone: "muted" },
  late_cancel: { text: "Cancelled late", tone: "bad" },
  no_show: { text: "Marked as missed", tone: "bad" },
};

export async function DetailPanel({ slotId, closeHref }: { slotId: string; closeHref: string }) {
  const viewer = await getViewer();
  if (!viewer.configured) return null;
  const { data, error } = await viewer.supabase.rpc("slot_details", { p_slot_id: slotId });
  if (error || !data) {
    return (
      <div className="panel detail">
        <Link href={closeHref} className="detail-close" aria-label="Close" scroll={false}>
          <Icon name="x" />
        </Link>
        <p className="err">{friendly(errorCode(error))}</p>
      </div>
    );
  }
  const d = data as unknown as SlotDetails;
  const poster = d.poster;
  const { data: stats } = poster ? await viewer.supabase.rpc("profile_stats", { p_user_id: poster.id }) : { data: null };
  const st = stats?.[0];
  const posterName = poster ? shortName(poster.display_name, poster.is_business) : "Poster";
  const app = d.my_application;
  const activeApp = app && ["applied", "confirmed", "waitlisted"].includes(app.status);
  const started = new Date(d.starts_at) <= new Date();
  const full = d.status === "full" || d.seats_taken >= d.seats;
  const summary = toSummary({ ...d, posterName });

  let cta: React.ReactNode;
  if (d.is_mine) {
    cta = (
      <Link className="btn btn-primary btn-block" href={`/my-slots?view=posted&slot=${d.id}`}>
        Manage your slot
      </Link>
    );
  } else if (app) {
    const s = APP_STATUS[app.status];
    cta = (
      <div style={{ display: "flex", gap: 10, alignItems: "center", flexWrap: "wrap" }}>
        <span className={`tag ${s?.tone ?? "muted"}`} style={{ fontSize: 14, padding: "6px 12px" }}>
          {s?.tone === "ok" ? <Icon name="check" /> : null}
          {s?.text ?? app.status}
          {app.status === "confirmed" && app.seat_no ? ` · seat ${app.seat_no}` : ""}
        </span>
        {activeApp && !started ? (
          <ActButton
            action={withdrawApplication.bind(null, app.id)}
            confirm={
              app.status === "confirmed" && msUntil(d.starts_at) < 18 * 3600 * 1000
                ? "This slot starts within 18 hours. Cancelling now counts as a late cancel and lowers your show-up rate. Cancel anyway?"
                : "Cancel your booking for this slot?"
            }
            okText="Cancelled."
            className="btn btn-ghost btn-sm"
          >
            Cancel booking
          </ActButton>
        ) : null}
      </div>
    );
  } else if (!["open", "full"].includes(d.status) || started) {
    cta = <span className="tag muted">This slot is closed to new bookings</span>;
  } else {
    cta = (
      <BookButton
        slot={summary}
        mode={d.booking_mode}
        className="btn btn-primary btn-block"
        label={full && d.booking_mode === "instant" ? "Join the waitlist" : d.booking_mode === "instant" ? "Book this slot instantly" : "Apply for this slot"}
      />
    );
  }

  return (
    <div className="panel detail">
      <Link href={closeHref} className="detail-close" aria-label="Close" scroll={false}>
        <Icon name="x" />
      </Link>
      <Board category={d.category} startsAt={d.starts_at} endsAt={d.ends_at} size="lg" day />
      <h3>{d.title}</h3>
      <span className="pay" style={{ fontSize: 22 }}>
        {inr(d.pay_per_person)} <small>per person · paid in cash or UPI at the end</small>
      </span>
      <dl className="kv">
        <dt>When</dt>
        <dd>{shortDate(d.starts_at)}</dd>
        <dt>Where</dt>
        <dd>
          {d.is_remote ? "Remote, from home" : [d.address_text, d.area_text, d.city].filter(Boolean).join(", ")}
          {!d.is_remote && d.address_text === undefined ? (
            <span className="hint" style={{ display: "block" }}>
              Exact address shared once you&apos;re confirmed.
            </span>
          ) : null}
        </dd>
        {d.description ? (
          <>
            <dt>You&apos;ll do</dt>
            <dd style={{ whiteSpace: "pre-line" }}>{d.description}</dd>
          </>
        ) : null}
        {d.report_note ? (
          <>
            <dt>Report to</dt>
            <dd>{d.report_note}</dd>
          </>
        ) : null}
        <dt>Spots</dt>
        <dd style={{ display: "flex", gap: 10, alignItems: "center", flexWrap: "wrap" }}>
          {d.seats_taken} of {d.seats} filled <SeatFill seats={d.seats} taken={d.seats_taken} small />
        </dd>
        <dt>Who can book</dt>
        <dd>
          {POLICY_LABEL[d.policy]} · {d.booking_mode === "instant" ? "instant booking" : "poster confirms"}
        </dd>
      </dl>
      {poster ? (
        <Link className="poster" href={`/u/${poster.id}`}>
          <Avatar id={poster.id} name={poster.display_name} square={poster.is_business} src={avatarUrl(poster.avatar_path)} />
          <div style={{ flex: 1, minWidth: 0 }}>
            <b>
              {posterName} {poster.is_business ? <BizTag /> : null} {poster.id_verified ? <Verified label="ID verified" /> : null}
            </b>
            <div className="stats">
              <span>{st?.slots_posted ?? 0} slots posted</span>
              {st?.rating_avg != null ? <span>★ {Number(st.rating_avg).toFixed(1)}</span> : <span>No ratings yet</span>}
              {st?.show_up_rate != null ? <span>Shows up {st.show_up_rate}%</span> : null}
            </div>
          </div>
        </Link>
      ) : null}
      <Cat category={d.category} />
      <div style={{ marginTop: 12 }}>{cta}</div>
      {!d.is_mine && !app ? (
        <div style={{ marginTop: 10 }}>
          <SaveButton slot={summary} />
        </div>
      ) : null}
      <div className="wa">
        <Icon name="msg" />
        Confirmation and reminders on WhatsApp.
      </div>
    </div>
  );
}
