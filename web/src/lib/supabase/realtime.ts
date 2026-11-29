"use client";

import { createClient, type SupabaseClient } from "@supabase/supabase-js";
import type { Database } from "@/lib/database.types";

// Browser client used only for Realtime. It never stores a session: auth lives in
// httpOnly cookies, and the server hands the short-lived access token to the
// component that subscribes (RLS applies to Realtime postgres_changes).
let client: SupabaseClient<Database> | null = null;

export function realtimeClient(url: string, anonKey: string, accessToken: string | null) {
  if (!client) {
    client = createClient<Database>(url, anonKey, {
      auth: { persistSession: false, autoRefreshToken: false, detectSessionInUrl: false },
    });
  }
  if (accessToken) client.realtime.setAuth(accessToken);
  return client;
}
