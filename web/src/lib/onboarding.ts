import "server-only";
import type { Supa } from "@/lib/supabase/server";

/** True until the signed-in user has saved or skipped the first-run preferences step. */
export async function needsPreferences(supabase: Supa): Promise<boolean> {
  const { data, error } = await supabase.from("preferences").select("onboarded_at").maybeSingle();
  if (error) return false;
  return !data?.onboarded_at;
}
