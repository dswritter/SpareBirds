"use client";

import { useEffect, useRef } from "react";
import { useRouter } from "next/navigation";
import { saveLocation } from "@/app/actions";
import { useApp } from "@/components/app-context";
import { LOC_COOKIE, parseSavedLocation, serializeSavedLocation } from "@/lib/saved-location";

const SKIP_KEY = "sb_loc_skip";
const WEEK = 7 * 86400000;

/**
 * Asks the browser for the visitor's location once, when no city or area is saved yet
 * (profile for signed-in users, a cookie for guests). If they decline we stay quiet for a week.
 */
export function AutoLocate({ hasPlace }: { hasPlace: boolean }) {
  const router = useRouter();
  const { toast } = useApp();
  const asked = useRef(false);

  useEffect(() => {
    if (hasPlace || asked.current || !navigator.geolocation) return;
    const cookie = document.cookie.split("; ").find((c) => c.startsWith(`${LOC_COOKIE}=`))?.slice(LOC_COOKIE.length + 1);
    if (parseSavedLocation(cookie)) return;
    const skipped = Number(localStorage.getItem(SKIP_KEY) ?? 0);
    if (skipped && Date.now() - skipped < WEEK) return;

    const timer = window.setTimeout(() => {
      asked.current = true;
      navigator.geolocation.getCurrentPosition(
        async (pos) => {
          const lat = pos.coords.latitude;
          const lng = pos.coords.longitude;
          const res = await saveLocation({ lat, lng });
          const area = res.ok ? (res.data?.area ?? "") : "";
          const city = res.ok ? (res.data?.city ?? "") : "";
          document.cookie = `${LOC_COOKIE}=${serializeSavedLocation({ lat, lng, area, city })}; path=/; max-age=${30 * 86400}; samesite=lax`;
          localStorage.removeItem(SKIP_KEY);
          toast(area || city ? `Showing slots near ${area || city}.` : "Showing slots near you.", "ok");
          router.refresh();
        },
        () => {
          localStorage.setItem(SKIP_KEY, String(Date.now()));
          toast("No problem. Set your area anytime in Profile.", "info");
        },
        { enableHighAccuracy: false, timeout: 15000, maximumAge: 600000 },
      );
    }, 1200);
    return () => window.clearTimeout(timer);
  }, [hasPlace, router, toast]);

  return null;
}
