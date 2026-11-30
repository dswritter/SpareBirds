"use client";

import { useEffect, useState } from "react";
import { useRouter } from "next/navigation";
import Link from "next/link";
import { realtimeClient } from "@/lib/supabase/realtime";
import { Icon } from "@/components/icons";

export type RealtimeAuth = { url: string; anonKey: string; accessToken: string } | null;

/** Bell with the unread count; bumps live on new notifications. */
export function Bell({ auth, userId, initial }: { auth: RealtimeAuth; userId: string; initial: number }) {
  const [count, setCount] = useState(initial);
  // eslint-disable-next-line react-hooks/set-state-in-effect
  useEffect(() => setCount(initial), [initial]);
  useEffect(() => {
    if (!auth) return;
    const sb = realtimeClient(auth.url, auth.anonKey, auth.accessToken);
    const ch = sb
      .channel(`notif:${userId}`)
      .on("postgres_changes", { event: "INSERT", schema: "public", table: "notifications", filter: `user_id=eq.${userId}` }, () =>
        setCount((c) => c + 1),
      )
      .subscribe();
    return () => {
      sb.removeChannel(ch);
    };
  }, [auth, userId]);
  return (
    <Link href="/notifications" className="bell" aria-label={count ? `Notifications, ${count} unread` : "Notifications"}>
      <Icon name="bell" />
      {count ? <b>{count > 9 ? "9+" : count}</b> : null}
    </Link>
  );
}

/** Refreshes the server-rendered applicant list whenever an application for this slot changes. */
export function LiveApplicants({ auth, slotId }: { auth: RealtimeAuth; slotId: string }) {
  const router = useRouter();
  const [live, setLive] = useState(false);
  useEffect(() => {
    if (!auth) return;
    const sb = realtimeClient(auth.url, auth.anonKey, auth.accessToken);
    let timer: number | undefined;
    const ch = sb
      .channel(`apps:${slotId}`)
      .on("postgres_changes", { event: "*", schema: "public", table: "applications", filter: `slot_id=eq.${slotId}` }, () => {
        window.clearTimeout(timer);
        timer = window.setTimeout(() => router.refresh(), 250);
      })
      .subscribe((status) => setLive(status === "SUBSCRIBED"));
    return () => {
      window.clearTimeout(timer);
      sb.removeChannel(ch);
    };
  }, [auth, slotId, router]);
  return live ? <span className="live">Live</span> : null;
}
