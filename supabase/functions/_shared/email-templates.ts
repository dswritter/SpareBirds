// Plain, mobile-friendly emails in the Painted Board look. Every interpolated value is HTML-escaped.

export type NotificationKind =
  | "booking_confirmed" | "application_received" | "application_confirmed" | "application_declined"
  | "waitlist_promoted" | "slot_reminder" | "slot_cancelled" | "slot_completed" | "review_received";

type Slot = {
  id: string; title: string; starts_at: string; ends_at: string;
  area_text: string | null; city: string | null; is_remote: boolean; pay_per_person: number;
} | null;

type Ctx = { name: string; slot: Slot; payload: Record<string, unknown>; appUrl: string };

const esc = (s: unknown) =>
  String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]!));

const IST = "Asia/Kolkata";
function when(slot: NonNullable<Slot>): string {
  const day = new Intl.DateTimeFormat("en-IN", { weekday: "short", day: "numeric", month: "short", timeZone: IST })
    .format(new Date(slot.starts_at));
  const t = (d: string) =>
    new Intl.DateTimeFormat("en-IN", { hour: "numeric", minute: "2-digit", hour12: true, timeZone: IST })
      .format(new Date(d)).replace(":00", "").toUpperCase();
  return `${day} · ${t(slot.starts_at)} – ${t(slot.ends_at)}`;
}

function layout(heading: string, lines: string[], cta: { label: string; href: string } | null, slot: Slot): string {
  const board = slot
    ? `<div style="display:inline-block;background:#16348A;color:#fff;font:700 15px Georgia,serif;padding:9px 12px;border-radius:7px;margin:0 0 12px">${esc(when(slot))}</div>
       <div style="font:600 17px Arial,sans-serif;color:#11172A;margin-bottom:4px">${esc(slot.title)}</div>
       <div style="font:14px Arial,sans-serif;color:#4A5268;margin-bottom:16px">${esc(slot.is_remote ? "Remote" : [slot.area_text, slot.city].filter(Boolean).join(", "))} · ₹${esc(slot.pay_per_person.toLocaleString("en-IN"))}</div>`
    : "";
  return `<!doctype html><html><body style="margin:0;background:#EEF1F7;padding:24px 12px">
  <div style="max-width:520px;margin:0 auto;background:#fff;border-radius:14px;overflow:hidden">
    <div style="background:#16348A;padding:16px 20px;font:700 22px Georgia,serif;color:#FFC62B">SpareBirds</div>
    <div style="padding:20px">
      <h1 style="font:700 20px Arial,sans-serif;color:#11172A;margin:0 0 14px">${esc(heading)}</h1>
      ${board}
      ${lines.map((l) => `<p style="font:15px/1.5 Arial,sans-serif;color:#4A5268;margin:0 0 10px">${esc(l)}</p>`).join("")}
      ${cta ? `<a href="${esc(cta.href)}" style="display:inline-block;margin-top:8px;background:#16348A;color:#fff;text-decoration:none;font:600 15px Arial,sans-serif;padding:12px 18px;border-radius:10px">${esc(cta.label)}</a>` : ""}
    </div>
  </div></body></html>`;
}

export function renderEmail(kind: NotificationKind, c: Ctx): { subject: string; html: string } | null {
  const s = c.slot;
  const slotUrl = s ? `${c.appUrl}/slots/${encodeURIComponent(s.id)}` : c.appUrl;
  const mySlots = `${c.appUrl}/my-slots`;
  switch (kind) {
    case "booking_confirmed":
    case "application_confirmed":
    case "waitlist_promoted":
      if (!s) return null;
      return {
        subject: `You're booked: ${s.title}`,
        html: layout(kind === "waitlist_promoted" ? "A seat opened up, you're in" : "You're booked!",
          [`Hi ${c.name}, your slot is confirmed.`, "Cancel at least 18 hours before the start to keep your show-up rate."],
          { label: "See slot details", href: slotUrl }, s),
      };
    case "application_received":
      if (!s) return null;
      return {
        subject: `New applicant for ${s.title}`,
        html: layout("Someone wants your slot", [`Hi ${c.name}, a new person applied. Review them in My slots.`],
          { label: "Review applicants", href: mySlots }, s),
      };
    case "application_declined":
      if (!s) return null;
      return {
        subject: `Update on ${s.title}`,
        html: layout("This one didn't work out", ["The poster picked someone else this time. There are more slots near you."],
          { label: "Explore slots", href: c.appUrl }, s),
      };
    case "slot_reminder":
      if (!s) return null;
      return {
        subject: `Tomorrow: ${s.title}`,
        html: layout("Reminder for your slot", ["Your slot starts soon. Check the reporting details before you leave."],
          { label: "Open slot", href: slotUrl }, s),
      };
    case "slot_cancelled":
      if (!s) return null;
      return {
        subject: `Cancelled: ${s.title}`,
        html: layout("The poster cancelled this slot", ["Sorry about that. It won't affect your show-up rate."],
          { label: "Find another slot", href: c.appUrl }, s),
      };
    case "slot_completed":
    case "review_received":
      return null; // in-app only for now
  }
}
