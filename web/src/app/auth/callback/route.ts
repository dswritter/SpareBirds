import { NextResponse, type NextRequest } from "next/server";
import { getSupabase } from "@/lib/supabase/server";
import { safeNext, withParam } from "@/lib/safe-next";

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
  // First sign-in with no pending action → preferences step.
  const isNew = Date.now() - new Date(data.user.created_at).getTime() < 10 * 60 * 1000;
  const dest = isNew && next === "/" ? "/onboarding" : next;
  return NextResponse.redirect(new URL(dest, url.origin));
}
