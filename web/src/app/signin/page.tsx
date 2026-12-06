import Link from "next/link";
import Image from "next/image";
import { redirect } from "next/navigation";
import type { Metadata } from "next";
import { getViewer } from "@/lib/session";
import { safeNext } from "@/lib/safe-next";
import { SignInForm } from "@/components/sign-in-form";

export const metadata: Metadata = { title: "Sign in" };

export default async function SignInPage({ searchParams }: PageProps<"/signin">) {
  const sp = await searchParams;
  const next = safeNext(Array.isArray(sp.next) ? sp.next[0] : sp.next);
  const viewer = await getViewer();
  if (viewer.user) redirect(next);
  const oauthError = sp.error === "oauth";

  return (
    <div className="auth-wrap">
      <div className="auth-hero">
        <Image src="/brand/logo-mark-on-dark.svg" alt="" width={96} height={96} priority unoptimized className="auth-mark" />
        <span className="wordmark">SpareBirds</span>
        <p>Weekend and time-slot work near you. Pick up a slot, or post one.</p>
        <div className="boards" aria-hidden="true">
          <span className="board sm c-promo">SAT 10–2</span>
          <span className="board sm c-events">SUN 8–1</span>
          <span className="board sm c-remote">TUE 7–9 PM</span>
          <span className="board sm c-tuition">WED 5–7 PM</span>
        </div>
      </div>
      <div className="auth-side">
        <div className="auth-card">
          <h1>Sign in or sign up</h1>
          <p className="muted" style={{ marginBottom: 16, fontSize: 15 }}>
            One account to book slots and to post them.
          </p>
          {oauthError ? (
            <p className="err" role="alert" style={{ marginBottom: 12 }}>
              Google sign-in didn&apos;t finish. Please try again.
            </p>
          ) : null}
          {!viewer.configured ? (
            <p className="notice bad" style={{ marginBottom: 14 }}>
              Backend not configured, so codes can&apos;t be sent yet.
            </p>
          ) : null}
          <SignInForm next={next} showName />
        </div>
        <div className="skip-row">
          <Link href="/" className="link">
            Skip for now, just look around
          </Link>
        </div>
      </div>
    </div>
  );
}
