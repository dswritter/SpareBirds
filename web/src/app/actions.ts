"use server";

import { headers } from "next/headers";
import { redirect } from "next/navigation";
import { revalidatePath } from "next/cache";
import { getSupabase } from "@/lib/supabase/server";
import { authErrorCopy, fail, type ActionResult } from "@/lib/errors";
import { safeNext } from "@/lib/safe-next";
import { needsPreferences } from "@/lib/onboarding";
import { CATEGORIES, POST_KINDS, type Category, type PostKind } from "@/lib/categories";
import type { Enums } from "@/lib/database.types";

// Every write goes through here so the Supabase session stays in httpOnly
// cookies. Each action re-reads the session itself; nothing is trusted from
// the client beyond the ids and form values, which the RPCs validate again.

async function client() {
  const supabase = await getSupabase();
  if (!supabase) return { supabase: null, uid: null } as const;
  const { data } = await supabase.auth.getUser();
  return { supabase, uid: data.user?.id ?? null } as const;
}

const NOT_CONFIGURED = fail("BACKEND_NOT_CONFIGURED");
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const isUuid = (v: unknown): v is string => typeof v === "string" && UUID.test(v);
const str = (v: FormDataEntryValue | null, max = 2000) => {
  const s = typeof v === "string" ? v.trim() : "";
  return s ? s.slice(0, max) : null;
};

// ------------------------------------------------------------------ auth

export type OtpChannel = "phone" | "email";

function normalisePhone(raw: string) {
  const digits = raw.replace(/\D/g, "");
  const ten = digits.length === 12 && digits.startsWith("91") ? digits.slice(2) : digits;
  return /^[6-9]\d{9}$/.test(ten) ? `+91${ten}` : null;
}

export async function sendOtp(input: {
  channel: OtpChannel;
  target: string;
  displayName?: string;
  isBusiness?: boolean;
  businessName?: string;
}): Promise<ActionResult<{ target: string }>> {
  const supabase = await getSupabase();
  if (!supabase) return NOT_CONFIGURED;

  const businessName = input.isBusiness ? input.businessName?.trim().slice(0, 120) : undefined;
  if (input.isBusiness && !businessName) {
    return { ok: false, code: "BUSINESS_NAME", message: "Add your business name to sign up as a business." };
  }
  // Sign-up metadata only takes effect on the first OTP request (new accounts).
  const data: Record<string, string | boolean> = { is_business: Boolean(input.isBusiness && businessName) };
  const displayName = input.displayName?.trim().slice(0, 80);
  if (displayName) data.display_name = displayName;
  if (businessName) data.business_name = businessName;

  if (input.channel === "phone") {
    const phone = normalisePhone(input.target);
    if (!phone) return { ok: false, code: "PHONE", message: "Enter a valid 10-digit Indian mobile number." };
    const { error } = await supabase.auth.signInWithOtp({ phone, options: { data, channel: "sms" } });
    if (error) return { ok: false, code: "AUTH", message: authErrorCopy(error.message) };
    return { ok: true, data: { target: phone } };
  }
  const email = input.target.trim().toLowerCase();
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || email.length > 254) {
    return { ok: false, code: "EMAIL", message: "Enter a valid email address." };
  }
  const { error } = await supabase.auth.signInWithOtp({ email, options: { data, shouldCreateUser: true } });
  if (error) return { ok: false, code: "AUTH", message: authErrorCopy(error.message) };
  return { ok: true, data: { target: email } };
}

export async function verifyOtp(input: {
  channel: OtpChannel;
  target: string;
  token: string;
}): Promise<ActionResult<{ needsOnboarding: boolean }>> {
  const supabase = await getSupabase();
  if (!supabase) return NOT_CONFIGURED;
  const token = input.token.replace(/\D/g, "");
  if (token.length < 6 || token.length > 10) return { ok: false, code: "TOKEN", message: "Enter the code we sent you." };
  const res =
    input.channel === "phone"
      ? await supabase.auth.verifyOtp({ phone: input.target, token, type: "sms" })
      : await supabase.auth.verifyOtp({ email: input.target, token, type: "email" });
  if (res.error || !res.data.user) return { ok: false, code: "AUTH", message: authErrorCopy(res.error?.message) };
  const needsOnboarding = await needsPreferences(supabase);
  revalidatePath("/", "layout");
  return { ok: true, data: { needsOnboarding } };
}

async function origin() {
  const h = await headers();
  const host = h.get("x-forwarded-host") ?? h.get("host") ?? "localhost:3000";
  const proto = h.get("x-forwarded-proto") ?? (host.startsWith("localhost") || host.startsWith("127.") ? "http" : "https");
  return `${proto}://${host}`;
}

export async function signInWithGoogle(next: string): Promise<ActionResult> {
  const supabase = await getSupabase();
  if (!supabase) return NOT_CONFIGURED;
  const callback = `${await origin()}/auth/callback?next=${encodeURIComponent(safeNext(next))}`;
  const { data, error } = await supabase.auth.signInWithOAuth({
    provider: "google",
    options: { redirectTo: callback },
  });
  if (error || !data.url) return { ok: false, code: "AUTH", message: authErrorCopy(error?.message) };
  redirect(data.url);
}

export async function signOut() {
  const supabase = await getSupabase();
  if (supabase) await supabase.auth.signOut();
  revalidatePath("/", "layout");
  redirect("/");
}

// ------------------------------------------------------------------ booking

export async function bookSlot(slotId: string, note?: string): Promise<ActionResult<{ status: string }>> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(slotId)) return fail("SLOT_NOT_FOUND");
  const { data, error } = await supabase.rpc("book_slot", { p_slot_id: slotId, p_note: note?.slice(0, 300) || null });
  if (error) return fail(error);
  revalidatePath("/", "layout");
  return { ok: true, data: { status: data.status } };
}

export async function withdrawApplication(applicationId: string): Promise<ActionResult<{ status: string }>> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(applicationId)) return fail("APPLICATION_NOT_FOUND");
  const { data, error } = await supabase.rpc("withdraw_application", { p_application_id: applicationId });
  if (error) return fail(error);
  revalidatePath("/", "layout");
  return { ok: true, data: { status: data.status } };
}

export async function confirmApplicant(applicationId: string): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(applicationId)) return fail("APPLICATION_NOT_FOUND");
  const { error } = await supabase.rpc("confirm_applicant", { p_application_id: applicationId });
  if (error) return fail(error);
  revalidatePath("/my-slots");
  return { ok: true };
}

export async function declineApplicant(applicationId: string): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(applicationId)) return fail("APPLICATION_NOT_FOUND");
  const { error } = await supabase.rpc("decline_applicant", { p_application_id: applicationId });
  if (error) return fail(error);
  revalidatePath("/my-slots");
  return { ok: true };
}

export async function markAttendance(
  applicationId: string,
  attended: boolean,
  payment: Enums<"payment_status"> = "unpaid",
): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(applicationId)) return fail("APPLICATION_NOT_FOUND");
  if (!["unpaid", "paid_upi", "paid_cash"].includes(payment)) return fail("INVALID_STATE");
  const { error } = await supabase.rpc("mark_attendance", {
    p_application_id: applicationId,
    p_attended: attended,
    p_payment: payment,
  });
  if (error) return fail(error);
  revalidatePath("/my-slots");
  return { ok: true };
}

export async function cancelSlot(slotId: string): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(slotId)) return fail("SLOT_NOT_FOUND");
  const { error } = await supabase.rpc("cancel_slot", { p_slot_id: slotId });
  if (error) return fail(error);
  revalidatePath("/", "layout");
  return { ok: true };
}

export async function leaveReview(slotId: string, subjectId: string, rating: number, body: string): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(slotId) || !isUuid(subjectId)) return fail("REVIEW_NOT_ALLOWED");
  const r = Math.round(rating);
  if (r < 1 || r > 5) return { ok: false, code: "RATING", message: "Pick 1 to 5 stars." };
  const { error } = await supabase.rpc("leave_review", {
    p_slot_id: slotId,
    p_subject_id: subjectId,
    p_rating: r,
    p_body: body.trim().slice(0, 600) || null,
  });
  if (error) return fail(error);
  revalidatePath("/my-slots");
  return { ok: true };
}

export async function toggleSavedWorker(workerId: string, save: boolean): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(workerId) || workerId === uid) return fail("INVALID_STATE");
  const { error } = save
    ? await supabase.from("saved_workers").upsert({ poster_id: uid, worker_id: workerId }, { ignoreDuplicates: true })
    : await supabase.from("saved_workers").delete().eq("poster_id", uid).eq("worker_id", workerId);
  if (error) return fail(error);
  revalidatePath("/my-slots");
  revalidatePath("/profile");
  return { ok: true };
}

// ------------------------------------------------------------------ posting

export type CreateSlotInput = {
  title: string;
  category: Category;
  startsAt: string; // UTC ISO, converted from IST on the client
  endsAt: string;
  pay: number;
  seats: number;
  isRemote: boolean;
  lat: number | null;
  lng: number | null;
  addressText: string;
  areaText: string;
  city: string;
  description: string;
  reportNote: string;
  bookingMode: Enums<"booking_mode">;
  policy: Enums<"booking_policy">;
  publish: boolean;
};

export async function createSlot(input: CreateSlotInput): Promise<ActionResult<{ id: string }>> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");

  const title = input.title.trim();
  if (title.length < 4 || title.length > 120) return { ok: false, code: "TITLE", message: "Give the slot a title of 4 to 120 characters." };
  if (!CATEGORIES.includes(input.category)) return { ok: false, code: "CATEGORY", message: "Pick a kind of work." };
  const s = new Date(input.startsAt);
  const e = new Date(input.endsAt);
  if (Number.isNaN(s.getTime()) || Number.isNaN(e.getTime())) return { ok: false, code: "TIME", message: "Pick a date and a start and end time." };
  if (e <= s) return { ok: false, code: "TIME", message: "The end time has to be after the start time." };
  if (e.getTime() - s.getTime() > 16 * 3600 * 1000) return { ok: false, code: "TIME", message: "A slot can be at most 16 hours long." };
  const pay = Math.round(input.pay);
  if (!(pay >= 0 && pay <= 100000)) return { ok: false, code: "PAY", message: "Pay has to be between ₹0 and ₹1,00,000." };
  const seats = Math.round(input.seats);
  if (!(seats >= 1 && seats <= 200)) return { ok: false, code: "SEATS", message: "You can ask for 1 to 200 people." };
  if (!["instant", "approve"].includes(input.bookingMode) || !["anyone_verified", "women_only", "saved_only"].includes(input.policy)) {
    return fail("INVALID_STATE");
  }
  const lat = input.isRemote ? null : input.lat;
  const lng = input.isRemote ? null : input.lng;

  const { data, error } = await supabase.rpc("create_slot", {
    p_title: title,
    p_category: input.category,
    p_starts_at: s.toISOString(),
    p_ends_at: e.toISOString(),
    p_pay_per_person: pay,
    p_seats: seats,
    p_is_remote: input.isRemote,
    p_lat: lat,
    p_lng: lng,
    p_address_text: input.isRemote ? null : input.addressText.trim().slice(0, 200) || null,
    p_area_text: input.areaText.trim().slice(0, 120) || null,
    p_city: input.city.trim().slice(0, 80) || null,
    p_description: input.description.trim().slice(0, 2000) || null,
    p_report_note: input.reportNote.trim().slice(0, 300) || null,
    p_booking_mode: input.bookingMode,
    p_policy: input.policy,
    p_publish: input.publish,
  });
  if (error) return fail(error);
  revalidatePath("/", "layout");
  return { ok: true, data: { id: data.id } };
}

// ------------------------------------------------------------------ preferences & profile

export type PreferencesInput = {
  scope: Enums<"explore_scope">;
  radiusKm: number;
  categories: Category[];
  availability: string;
  minPay: number;
  womenSafeFirst: boolean;
  includeRemote: boolean;
  /** "Whole city" target; null means the profile's city. */
  city: string | null;
};

export async function savePreferences(input: PreferencesInput): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!["nearby", "city", "remote"].includes(input.scope)) return fail("INVALID_STATE");
  if (!/^[01]{21}$/.test(input.availability)) return fail("INVALID_STATE");
  const categories = input.categories.filter((c) => CATEGORIES.includes(c));
  const city = input.city?.trim().replace(/\s+/g, " ").slice(0, 60) || null;
  if (city && city.length < 2) return { ok: false, code: "CITY", message: "Enter a city name." };
  const { error } = await supabase
    .from("preferences")
    .update({
      scope: input.scope,
      radius_km: Math.min(50, Math.max(1, Math.round(input.radiusKm))),
      categories: categories.length ? categories : CATEGORIES,
      availability: input.availability,
      min_pay: Math.max(0, Math.round(input.minPay) || 0),
      women_safe_first: Boolean(input.womenSafeFirst),
      include_remote: input.scope === "remote" || Boolean(input.includeRemote),
      city,
      onboarded_at: new Date().toISOString(),
    })
    .eq("user_id", uid);
  if (error) return fail(error);
  revalidatePath("/", "layout");
  return { ok: true };
}

/** "Skip" on the first-run preferences step: don't ask again; settings can still change them. */
export async function skipPreferences(): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  const { error } = await supabase
    .from("preferences")
    .update({ onboarded_at: new Date().toISOString() })
    .eq("user_id", uid)
    .is("onboarded_at", null);
  if (error) return fail(error);
  return { ok: true };
}

export async function updateProfile(form: FormData): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  const displayName = str(form.get("display_name"), 80);
  if (!displayName) return { ok: false, code: "NAME", message: "Your name can't be empty." };
  const skills = (str(form.get("skills"), 600) ?? "")
    .split(",")
    .map((s) => s.trim().slice(0, 40))
    .filter(Boolean)
    .slice(0, 20);
  const languages = (str(form.get("languages"), 300) ?? "")
    .split(",")
    .map((s) => s.trim().slice(0, 30))
    .filter(Boolean)
    .slice(0, 10);
  const update: {
    display_name: string;
    bio: string | null;
    home_area: string | null;
    city: string | null;
    skills: string[];
    languages: string[];
    business_name?: string;
  } = {
    display_name: displayName,
    bio: str(form.get("bio"), 600),
    home_area: str(form.get("home_area"), 120),
    city: str(form.get("city"), 80),
    skills,
    languages,
  };
  const businessName = str(form.get("business_name"), 120);
  if (businessName) update.business_name = businessName;
  const { error } = await supabase.from("profiles").update(update).eq("id", uid);
  if (error) return fail(error);
  revalidatePath("/profile");
  return { ok: true };
}

// ------------------------------------------------------------------ messages

export type ChatMessage = { id: string; application_id: string; sender_id: string; body: string; created_at: string };

export async function sendMessage(applicationId: string, body: string): Promise<ActionResult<{ message: ChatMessage }>> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(applicationId)) return fail("APPLICATION_NOT_FOUND");
  const { data, error } = await supabase.rpc("send_message", { p_application_id: applicationId, p_body: body });
  if (error || !data) return fail(error ?? "UNKNOWN");
  return { ok: true, data: { message: data as ChatMessage } };
}

export async function markThreadRead(applicationId: string): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase || !uid || !isUuid(applicationId)) return { ok: true };
  await supabase.rpc("mark_thread_read", { p_application_id: applicationId });
  revalidatePath("/messages", "layout");
  return { ok: true };
}

// ------------------------------------------------------------------ location

/**
 * Turns the browser's coordinates into a locality + city (OpenStreetMap Nominatim) and, for a signed-in user whose
 * profile has no city or area yet, fills only the empty fields. Coordinates are sent to Nominatim and nowhere else.
 */
export async function saveLocation(input: { lat: number; lng: number }): Promise<ActionResult<{ area: string; city: string }>> {
  const { lat, lng } = input;
  if (!Number.isFinite(lat) || !Number.isFinite(lng) || Math.abs(lat) > 90 || Math.abs(lng) > 180) return fail("INVALID_STATE");
  let area = "";
  let city = "";
  try {
    const url = `https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=14&addressdetails=1&accept-language=en&lat=${lat.toFixed(5)}&lon=${lng.toFixed(5)}`;
    const res = await fetch(url, { headers: { "user-agent": "SpareBirds/1.0 (https://sparebirds.com)" }, signal: AbortSignal.timeout(4000), cache: "no-store" });
    if (res.ok) {
      const a = ((await res.json()) as { address?: Record<string, string> }).address ?? {};
      area = a.suburb ?? a.neighbourhood ?? a.city_district ?? a.quarter ?? a.village ?? "";
      city = a.city ?? a.town ?? a.state_district ?? a.county ?? "";
    }
  } catch {
    // Lookup is best effort: Explore still works from the coordinates.
  }
  area = area.slice(0, 120);
  city = city.replace(/ district$/i, "").slice(0, 80);

  const { supabase, uid } = await client();
  if (supabase && uid && (area || city)) {
    const { data: me } = await supabase.from("profiles").select("city, home_area").eq("id", uid).maybeSingle();
    const patch: { city?: string; home_area?: string } = {};
    if (me && !me.city && city) patch.city = city;
    if (me && !me.home_area && area) patch.home_area = area;
    if (Object.keys(patch).length) {
      await supabase.from("profiles").update(patch).eq("id", uid);
      revalidatePath("/", "layout");
    }
  }
  return { ok: true, data: { area, city } };
}

// ------------------------------------------------------------------ community

export async function createPost(input: {
  kind: PostKind;
  title: string;
  body: string;
  linkedSlotId: string | null;
  city: string | null;
  areaText: string | null;
}): Promise<ActionResult<{ id: string }>> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!POST_KINDS.includes(input.kind)) return { ok: false, code: "KIND", message: "Pick what kind of post this is." };
  const title = input.title.trim();
  if (title.length < 4 || title.length > 160) return { ok: false, code: "TITLE", message: "Give your post a title of 4 to 160 characters." };
  const linked = input.linkedSlotId && isUuid(input.linkedSlotId) ? input.linkedSlotId : null;
  const { data, error } = await supabase
    .from("community_posts")
    .insert({
      author_id: uid,
      kind: input.kind,
      title,
      body: input.body.trim().slice(0, 4000) || null,
      linked_slot_id: linked,
      city: input.city?.trim().slice(0, 80) || null,
      area_text: input.areaText?.trim().slice(0, 120) || null,
    })
    .select("id")
    .single();
  if (error) return fail(error);
  revalidatePath("/community");
  return { ok: true, data: { id: data.id } };
}

export async function deletePost(postId: string): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(postId)) return fail("INVALID_STATE");
  const { error } = await supabase.from("community_posts").delete().eq("id", postId).eq("author_id", uid);
  if (error) return fail(error);
  revalidatePath("/community");
  return { ok: true };
}

export async function toggleLike(postId: string, like: boolean): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(postId)) return fail("INVALID_STATE");
  const { error } = like
    ? await supabase.from("post_likes").upsert({ post_id: postId, user_id: uid }, { ignoreDuplicates: true })
    : await supabase.from("post_likes").delete().eq("post_id", postId).eq("user_id", uid);
  if (error) return fail(error);
  revalidatePath("/community");
  return { ok: true };
}

export async function addReply(postId: string, body: string): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  if (!isUuid(postId)) return fail("INVALID_STATE");
  const text = body.trim().slice(0, 2000);
  if (!text) return { ok: false, code: "BODY", message: "Write something first." };
  const { error } = await supabase.from("post_replies").insert({ post_id: postId, author_id: uid, body: text });
  if (error) return fail(error);
  revalidatePath("/community");
  return { ok: true };
}

export async function markNotificationsRead(): Promise<ActionResult> {
  const { supabase, uid } = await client();
  if (!supabase) return NOT_CONFIGURED;
  if (!uid) return fail("AUTH_REQUIRED");
  const { error } = await supabase
    .from("notifications")
    .update({ read_at: new Date().toISOString() })
    .eq("user_id", uid)
    .is("read_at", null);
  if (error) return fail(error);
  revalidatePath("/", "layout");
  return { ok: true };
}
