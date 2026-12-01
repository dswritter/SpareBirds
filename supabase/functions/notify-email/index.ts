// Sends booking and activity emails through Resend.
// Triggered by a Database Webhook: table public.notifications, event INSERT, HTTP POST to this
// function with header "x-webhook-secret: <NOTIFY_WEBHOOK_SECRET>".
//
// Env: RESEND_API_KEY, EMAIL_FROM (e.g. "SpareBirds <hello@yourdomain>"), APP_URL,
//      NOTIFY_WEBHOOK_SECRET, plus SUPABASE_URL / SUPABASE_SERVICE_ROLE_KEY (provided by Supabase).

import { createClient } from "npm:@supabase/supabase-js@2";
import { renderEmail, type NotificationKind } from "../_shared/email-templates.ts";

type WebhookBody = {
  type: "INSERT";
  table: string;
  record: { id: string; user_id: string; kind: NotificationKind; slot_id: string | null; payload: Record<string, unknown> };
};

function timingSafeEqual(a: string, b: string): boolean {
  const enc = new TextEncoder();
  const x = enc.encode(a), y = enc.encode(b);
  if (x.length !== y.length) return false;
  let diff = 0;
  for (let i = 0; i < x.length; i++) diff |= x[i] ^ y[i];
  return diff === 0;
}

const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { "content-type": "application/json" } });

Deno.serve(async (req) => {
  if (req.method !== "POST") return json(405, { error: "method_not_allowed" });

  const expected = Deno.env.get("NOTIFY_WEBHOOK_SECRET") ?? "";
  const got = req.headers.get("x-webhook-secret") ?? "";
  if (!expected || !timingSafeEqual(expected, got)) return json(401, { error: "unauthorized" });

  const body = (await req.json().catch(() => null)) as WebhookBody | null;
  if (!body || body.type !== "INSERT" || body.table !== "notifications" || !body.record?.user_id) {
    return json(400, { error: "bad_request" });
  }
  const n = body.record;

  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
    auth: { persistSession: false },
  });

  const { data: userRes, error: userErr } = await admin.auth.admin.getUserById(n.user_id);
  const email = userRes?.user?.email;
  if (userErr || !email || !userRes.user.email_confirmed_at) {
    return json(200, { skipped: "no_verified_email" }); // phone-only users get push/in-app only
  }

  const [{ data: profile }, { data: slot }] = await Promise.all([
    admin.from("profiles").select("display_name").eq("id", n.user_id).single(),
    n.slot_id
      ? admin.from("slots").select("id,title,starts_at,ends_at,area_text,city,is_remote,pay_per_person").eq("id", n.slot_id).single()
      : Promise.resolve({ data: null }),
  ]);

  const message = renderEmail(n.kind, {
    name: profile?.display_name ?? "there",
    slot,
    payload: n.payload ?? {},
    appUrl: Deno.env.get("APP_URL") ?? "https://sparebirds.com",
  });
  if (!message) return json(200, { skipped: "kind_not_emailed" });

  const res = await fetch("https://api.resend.com/emails", {
    method: "POST",
    headers: {
      authorization: `Bearer ${Deno.env.get("RESEND_API_KEY")}`,
      "content-type": "application/json",
      "idempotency-key": `notification-${n.id}`,
    },
    body: JSON.stringify({ from: Deno.env.get("EMAIL_FROM"), to: [email], ...message }),
    signal: AbortSignal.timeout(10_000),
  });
  if (!res.ok) {
    console.error(JSON.stringify({ event: "email_failed", notification: n.id, status: res.status }));
    return json(502, { error: "email_failed" }); // webhook retries
  }

  await admin.from("notifications").update({ emailed_at: new Date().toISOString() }).eq("id", n.id);
  console.log(JSON.stringify({ event: "email_sent", notification: n.id, kind: n.kind }));
  return json(200, { sent: true });
});
