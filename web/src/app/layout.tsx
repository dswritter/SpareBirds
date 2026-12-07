import type { Metadata, Viewport } from "next";
import { Suspense } from "react";
import { connection } from "next/server";
import Link from "next/link";
import Image from "next/image";
import { Alfa_Slab_One, Hind } from "next/font/google";
import "./globals.css";
import { getViewer, avatarUrl } from "@/lib/session";
import { getSupabaseConfig } from "@/lib/env";
import { AppProvider } from "@/components/app-context";
import { IconSprite, Icon } from "@/components/icons";
import { TabBar, TopNav } from "@/components/nav";
import { PostSlotButton, Resumer } from "@/components/slot-actions";
import { Bell, type RealtimeAuth } from "@/components/live";
import { Avatar } from "@/components/ui";
import { RouteProgress } from "@/components/route-progress";
import { AutoLocate } from "@/components/auto-locate";

// Alfa Slab One: only time-slot boards, the wordmark and big numbers. Hind: all UI.
const alfa = Alfa_Slab_One({ weight: "400", subsets: ["latin"], variable: "--font-alfa", display: "swap" });
const hind = Hind({ weight: ["400", "500", "600", "700"], subsets: ["latin"], variable: "--font-hind", display: "swap" });

export const metadata: Metadata = {
  metadataBase: new URL("https://sparebirds.com"),
  title: { default: "SpareBirds · weekend and time-slot work near you", template: "%s · SpareBirds" },
  description: "Pick up a weekend or evening slot near you, or post one. Event staff, promotions, tuition and remote gigs.",
};

export const viewport: Viewport = { themeColor: "#16348A", width: "device-width", initialScale: 1 };

export default async function RootLayout({ children }: LayoutProps<"/">) {
  // Every page renders per request: the CSP nonce from src/proxy.ts and the session cookie both need it.
  await connection();
  const viewer = await getViewer();
  const cfg = getSupabaseConfig();

  let unread = 0;
  let unreadMsgs = 0;
  let newApplicants = false;
  let realtime: RealtimeAuth = null;
  if (viewer.configured && viewer.user) {
    const [{ count }, counts, { data: sess }, msgs] = await Promise.all([
      viewer.supabase.from("notifications").select("id", { count: "exact", head: true }).is("read_at", null),
      viewer.supabase.rpc("my_slot_counts"),
      viewer.supabase.auth.getSession(),
      viewer.supabase.rpc("unread_message_count"),
    ]);
    unread = count ?? 0;
    unreadMsgs = typeof msgs.data === "number" ? msgs.data : 0;
    newApplicants = (counts.data?.[0]?.new_applicants ?? 0) > 0;
    if (cfg && sess.session) realtime = { url: cfg.url, anonKey: cfg.anonKey, accessToken: sess.session.access_token };
  }

  const p = viewer.profile;
  const name = p ? (p.is_business ? (p.business_name ?? p.display_name) : p.display_name) : null;

  return (
    <html lang="en-IN" className={`${alfa.variable} ${hind.variable}`}>
      <body>
        <IconSprite />
        <AppProvider
          viewer={{
            configured: viewer.configured,
            signedIn: Boolean(viewer.user),
            userId: viewer.user?.id ?? null,
            isBusiness: Boolean(p?.is_business),
            displayName: name,
          }}
        >
          <Suspense fallback={null}>
            <RouteProgress />
          </Suspense>
          <header className="topbar">
            <Link href="/" className="wordmark" aria-label="SpareBirds home">
              <Image src="/brand/logo-horizontal-on-dark.svg" alt="SpareBirds" width={167} height={40} priority unoptimized />
            </Link>
            <TopNav newApplicants={newApplicants} unreadMessages={unreadMsgs > 0} />
            <div className="right">
              <PostSlotButton />
              {viewer.user ? (
                <>
                  <Link href="/messages" className="bell msgbtn" aria-label={unreadMsgs ? `Messages, ${unreadMsgs} unread` : "Messages"}>
                    <Icon name="msg" />
                    {unreadMsgs ? <b>{unreadMsgs > 9 ? "9+" : unreadMsgs}</b> : null}
                  </Link>
                  <Bell auth={realtime} userId={viewer.user.id} initial={unread} />
                  <Avatar id={viewer.user.id} name={name ?? "Me"} square={p?.is_business} src={avatarUrl(p?.avatar_path)} href="/profile" />
                </>
              ) : (
                <Link href="/signin" className="btn btn-line btn-sm">
                  Sign in
                </Link>
              )}
            </div>
          </header>
          {!viewer.configured ? (
            <div className="configbar" role="status">
              <Icon name="alert" />
              <span>
                <b>Backend not configured.</b>{" "}
                <span className="long">
                  Add <code>NEXT_PUBLIC_SUPABASE_URL</code> and <code>NEXT_PUBLIC_SUPABASE_ANON_KEY</code> to <code>web/.env.local</code> to load real
                  slots. Everything else still renders.
                </span>
                <span className="short">
                  See <code>web/.env.example</code>.
                </span>
              </span>
            </div>
          ) : null}
          <div className="page">{children}</div>
          <footer className="sitefoot">
            <span>&copy; 2026 SpareBirds</span>
            <Link href="/privacy">Privacy</Link>
            <Link href="/terms">Terms</Link>
            <a href="mailto:chirp@sparebirds.com">Contact</a>
          </footer>
          <AutoLocate hasPlace={Boolean(p?.city || p?.home_area)} />
          <TabBar />
          <Suspense fallback={null}>
            <Resumer />
          </Suspense>
        </AppProvider>
      </body>
    </html>
  );
}
