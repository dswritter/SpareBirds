import "server-only";
import { createServerClient } from "@supabase/ssr";
import { cookies } from "next/headers";
import { getSupabaseConfig } from "@/lib/env";
import type { Database } from "@/lib/database.types";

export const AUTH_COOKIE_OPTIONS = {
  path: "/",
  sameSite: "lax" as const,
  httpOnly: true,
  secure: process.env.NODE_ENV === "production",
};

export type Supa = ReturnType<typeof createServerClient<Database>>;

/**
 * Server-side Supabase client bound to the request's cookies. Session cookies
 * are httpOnly: the browser never sees the refresh token, and every read and
 * write goes through Server Components or Server Actions.
 *
 * Returns null when the backend isn't configured, so pages can render a
 * "Backend not configured" state instead of crashing.
 */
export async function getSupabase(): Promise<Supa | null> {
  const cfg = getSupabaseConfig();
  if (!cfg) return null;
  const cookieStore = await cookies();
  return createServerClient<Database>(cfg.url, cfg.anonKey, {
    cookieOptions: AUTH_COOKIE_OPTIONS,
    cookies: {
      getAll() {
        return cookieStore.getAll();
      },
      setAll(toSet) {
        try {
          for (const { name, value, options } of toSet) {
            cookieStore.set(name, value, { ...options, ...AUTH_COOKIE_OPTIONS });
          }
        } catch {
          // Called from a Server Component: cookies are read-only there.
          // src/proxy.ts refreshes the session on every request instead.
        }
      },
    },
  });
}
