import { NextResponse, type NextRequest } from "next/server";
import { getSupabase } from "@/lib/supabase/server";
import { safeNext, withParam } from "@/lib/safe-next";
import { needsPreferences } from "@/lib/onboarding";

// Google OAuth (PKCE) lands here. The code verifier lives in an httpOnly cookie
// set by the server action that started the flow.
export async function GET(request: NextRequest) {
  const url = request.nextUrl;
  const next = safeNext(url.searchParams.get("next"));
  const code = url.searchParams.get("code");
  const supabase = await getSupabase();
  if (!supabase || !code) {
    return NextResponse.redirect(new URL(withParam("/signin", "error", "oauth"), url.origin));
  }
  const { data, error } = await supabase.auth.exchangeCodeForSession(code);
  if (error || !data.user) {
    return NextResponse.redirect(new URL(withParam("/signin", "error", "oauth"), url.origin));
  }
  // Preferences are asked once per account (not per sign-in), and never over a pending action.
  const dest = next === "/" && (await needsPreferences(supabase)) ? "/onboarding" : next;
  return NextResponse.redirect(new URL(dest, url.origin));
}
