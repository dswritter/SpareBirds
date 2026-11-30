import type { Metadata } from "next";
import Link from "next/link";
import { getViewer } from "@/lib/session";
import { NotConfigured } from "@/components/ui";
import { SignInForm } from "@/components/sign-in-form";
import { ActButton } from "@/components/act-button";
import { markNotificationsRead } from "@/app/actions";
import { relativeTime } from "@/lib/format";

export const metadata: Metadata = { title: "Notifications" };

const COPY: Record<string, string> = {
  booking_confirmed: "You're booked",
  application_received: "New applicant on your slot",
  application_confirmed: "You've been confirmed",
  application_declined: "Not picked this time",
  waitlist_promoted: "A seat opened up: you're in",
  slot_reminder: "Reminder: your slot is coming up",
  slot_cancelled: "A slot you booked was cancelled",
  slot_completed: "Slot marked complete",
  review_received: "You got a new review",
};

export default async function NotificationsPage() {
  const viewer = await getViewer();
  if (!viewer.configured) return <div className="narrow"><NotConfigured what="Notifications" /></div>;
  if (!viewer.user) {
    return (
      <div className="narrow">
        <div className="panel">
          <h1 className="m-title">Notifications</h1>
          <SignInForm next="/notifications" />
        </div>
      </div>
    );
  }
  const { data } = await viewer.supabase
    .from("notifications")
    .select("id, kind, slot_id, read_at, created_at, slot:slots!notifications_slot_id_fkey(id, title)")
    .order("created_at", { ascending: false })
    .limit(50);
  type Row = { id: string; kind: string; slot_id: string | null; read_at: string | null; created_at: string; slot: { id: string; title: string } | null };
  const rows = (data ?? []) as unknown as Row[];
  const unread = rows.filter((r) => !r.read_at).length;
  return (
    <div className="narrow">
      <div className="section-title">
        <h1>Notifications</h1>
        {unread ? (
          <ActButton action={markNotificationsRead} okText="All caught up.">
            Mark all as read
          </ActButton>
        ) : null}
      </div>
      <div className="panel" style={{ padding: "4px 22px" }}>
        {rows.length === 0 ? <p className="empty">Nothing yet. Booking updates show up here and on WhatsApp.</p> : null}
        {rows.map((r) => {
          const href = r.kind === "application_received" && r.slot_id ? `/my-slots?view=posted&slot=${r.slot_id}` : r.slot_id ? `/my-slots?view=applied&slot=${r.slot_id}` : "/my-slots";
          return (
            <Link key={r.id} href={href} className="setrow" style={{ fontWeight: r.read_at ? 400 : 600 }}>
              {!r.read_at ? <span className="dotn" style={{ width: 8, height: 8, borderRadius: 99, background: "var(--board)" }} aria-label="unread" /> : null}
              <span style={{ minWidth: 0 }}>
                {COPY[r.kind] ?? "Update"}
                {r.slot ? <span className="muted" style={{ display: "block", fontSize: 13, fontWeight: 400 }}>{r.slot.title}</span> : null}
              </span>
              <span className="v">{relativeTime(r.created_at)}</span>
            </Link>
          );
        })}
      </div>
    </div>
  );
}
