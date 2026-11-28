// Supabase Auth "Send SMS" hook: Auth generates the OTP and calls this function to deliver it.
// Configure in Dashboard → Authentication → Hooks → Send SMS → HTTPS, pointing at this function,
// and store the generated secret as SEND_SMS_HOOK_SECRET ("v1,whsec_...").
//
// Security: the request is verified with Standard Webhooks signatures; the OTP and full phone
// number are never logged.

import { Webhook } from "npm:standardwebhooks@1.0.0";
import { getOtpProvider, maskPhone } from "../_shared/otp-provider.ts";

type HookPayload = { user: { id: string; phone: string }; sms: { otp: string } };

const E164 = /^\+[1-9][0-9]{7,14}$/;

function hookError(status: number, message: string) {
  return new Response(JSON.stringify({ error: { http_code: status, message } }), {
    status,
    headers: { "content-type": "application/json" },
  });
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return hookError(405, "Method not allowed");

  const secret = Deno.env.get("SEND_SMS_HOOK_SECRET");
  if (!secret) {
    console.error(JSON.stringify({ event: "sms_hook_misconfigured" }));
    return hookError(500, "SMS delivery is not configured");
  }

  const raw = await req.text();
  if (raw.length > 10_000) return hookError(413, "Payload too large");

  let payload: HookPayload;
  try {
    const wh = new Webhook(secret.replace(/^v1,whsec_/, ""));
    payload = wh.verify(raw, Object.fromEntries(req.headers)) as HookPayload;
  } catch {
    console.warn(JSON.stringify({ event: "sms_hook_bad_signature" }));
    return hookError(401, "Invalid signature");
  }

  const phone = payload?.user?.phone?.startsWith("+") ? payload.user.phone : `+${payload?.user?.phone ?? ""}`;
  const otp = payload?.sms?.otp ?? "";
  if (!E164.test(phone) || !/^[0-9]{4,10}$/.test(otp)) return hookError(400, "Invalid phone or code");

  try {
    await getOtpProvider().send(phone, otp);
    console.log(JSON.stringify({ event: "otp_sent", user: payload.user.id, phone: maskPhone(phone) }));
    return new Response("{}", { status: 200, headers: { "content-type": "application/json" } });
  } catch (e) {
    console.error(JSON.stringify({ event: "otp_send_failed", phone: maskPhone(phone), reason: (e as Error).message }));
    return hookError(502, "Could not send the code. Please try again.");
  }
});
