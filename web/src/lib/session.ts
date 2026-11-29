import "server-only";
import { cache } from "react";
import { getSupabase, type Supa } from "@/lib/supabase/server";
import type { Tables } from "@/lib/database.types";

export type Profile = Tables<"profiles">;

export type Viewer =
  | { configured: false; supabase: null; user: null; profile: null }
  | { configured: true; supabase: Supa; user: null; profile: null }
  | {
      configured: true;
      supabase: Supa;
      user: { id: string; phone?: string; email?: string; created_at: string };
      profile: Profile | null;
    };

/** The current request's Supabase client, user and profile. Cached per request. */
export const getViewer = cache(async (): Promise<Viewer> => {
  const supabase = await getSupabase();
  if (!supabase) return { configured: false, supabase: null, user: null, profile: null };
  let user = null;
  try {
    const { data } = await supabase.auth.getUser();
    user = data.user;
  } catch {
    user = null;
  }
  if (!user) return { configured: true, supabase, user: null, profile: null };
  const { data: profile } = await supabase.from("profiles").select("*").eq("id", user.id).maybeSingle();
  return {
    configured: true,
    supabase,
    user: { id: user.id, phone: user.phone, email: user.email, created_at: user.created_at },
    profile: profile ?? null,
  };
});

/** Public avatar URL from profiles.avatar_path. */
export function avatarUrl(path: string | null | undefined) {
  if (!path) return null;
  const base = process.env.NEXT_PUBLIC_SUPABASE_URL?.replace(/\/+$/, "");
  if (!base) return null;
  return `${base}/storage/v1/object/public/avatars/${path.split("/").map(encodeURIComponent).join("/")}`;
}
