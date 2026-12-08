"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { sendOtp, signInWithGoogle, verifyOtp, type OtpChannel } from "@/app/actions";
import { Icon } from "@/components/icons";

/**
 * Phone OTP first, Google and email as alternatives. The OTP request carries the
 * sign-up metadata (display_name, is_business, business_name); it only takes
 * effect when the number is new. Auth runs in Server Actions, so the session
 * lands in httpOnly cookies.
 */
export function SignInForm({
  next,
  fromGate,
  showName,
  onSignedIn,
}: {
  next: string;
  fromGate?: boolean;
  showName?: boolean;
  onSignedIn?: () => void;
}) {
  const router = useRouter();
  const [channel, setChannel] = useState<OtpChannel>("phone");
  const [target, setTarget] = useState("");
  const [sentTo, setSentTo] = useState<string | null>(null);
  const [code, setCode] = useState("");
  const [isBusiness, setIsBusiness] = useState(false);
  const [businessName, setBusinessName] = useState("");
  const [displayName, setDisplayName] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [pending, start] = useTransition();

  const send = () =>
    start(async () => {
      setError(null);
      const res = await sendOtp({ channel, target, displayName, isBusiness, businessName });
      if (!res.ok) return setError(res.message);
      setSentTo(res.data?.target ?? target);
      setCode("");
    });

  const verify = () =>
    start(async () => {
      if (!sentTo) return;
      setError(null);
      const res = await verifyOtp({ channel, target: sentTo, token: code });
      if (!res.ok) return setError(res.message);
      onSignedIn?.();
      // An account that hasn't set preferences yet, with no pending action, goes to the preferences step.
      const dest = res.data?.needsOnboarding && !fromGate ? `/onboarding?next=${encodeURIComponent(next)}` : next;
      router.push(dest);
      router.refresh();
    });

  const google = () =>
    start(async () => {
      setError(null);
      const res = await signInWithGoogle(next);
      if (res && !res.ok) setError(res.message);
    });

  if (sentTo) {
    return (
      <form
        onSubmit={(e) => {
          e.preventDefault();
          verify();
        }}
      >
        <div className="field" style={{ marginBottom: 10 }}>
          <label htmlFor="otp-code">Enter the code sent to {channel === "phone" ? formatPhone(sentTo) : sentTo}</label>
          <input
            id="otp-code"
            className="input otp"
            inputMode="numeric"
            autoComplete="one-time-code"
            maxLength={10}
            value={code}
            onChange={(e) => setCode(e.target.value.replace(/\D/g, ""))}
            autoFocus
          />
        </div>
        {error ? <p className="err" role="alert" style={{ marginBottom: 10 }}>{error}</p> : null}
        <button className="btn btn-primary" style={{ width: "100%", height: 48 }} disabled={pending || code.length < 6}>
          {pending ? "Checking…" : "Verify and continue"}
        </button>
        <div style={{ display: "flex", justifyContent: "space-between", marginTop: 12, fontSize: 14 }}>
          <button type="button" className="link" onClick={() => setSentTo(null)}>
            Change {channel === "phone" ? "number" : "email"}
          </button>
          <button type="button" className="link" onClick={send} disabled={pending}>
            Send a new code
          </button>
        </div>
      </form>
    );
  }

  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        send();
      }}
    >
      {channel === "phone" ? (
        <div className="field" style={{ marginBottom: 10 }}>
          <label htmlFor="otp-phone">Mobile number</label>
          <div className="phonein">
            <span>+91</span>
            <input
              id="otp-phone"
              type="tel"
              inputMode="numeric"
              autoComplete="tel-national"
              placeholder="98450 12345"
              maxLength={14}
              value={target}
              onChange={(e) => setTarget(e.target.value)}
            />
          </div>
        </div>
      ) : (
        <div className="field" style={{ marginBottom: 10 }}>
          <label htmlFor="otp-email">Email</label>
          <input id="otp-email" className="input" type="email" autoComplete="email" value={target} onChange={(e) => setTarget(e.target.value)} />
        </div>
      )}

      {showName ? (
        <div className="field" style={{ marginBottom: 10 }}>
          <label htmlFor="su-name">
            Your name <span className="muted" style={{ fontWeight: 500 }}>(if you&apos;re new)</span>
          </label>
          <input id="su-name" className="input" autoComplete="name" maxLength={80} value={displayName} onChange={(e) => setDisplayName(e.target.value)} />
        </div>
      ) : null}

      <label className="check" style={{ marginBottom: isBusiness ? 0 : 14 }}>
        <input type="checkbox" className="sr-only" checked={isBusiness} onChange={(e) => setIsBusiness(e.target.checked)} />
        <span className="box">
          <Icon name="check" />
        </span>
        <span>
          <b>I&apos;m a business</b>
          <small>Tick this if you&apos;ll only post slots and never apply, e.g. a shop, café or event company.</small>
        </span>
      </label>
      {isBusiness ? (
        <div className="field" style={{ margin: "12px 0 14px" }}>
          <label htmlFor="su-biz">Business name</label>
          <input id="su-biz" className="input" maxLength={120} autoComplete="organization" value={businessName} onChange={(e) => setBusinessName(e.target.value)} required />
        </div>
      ) : null}

      {error ? <p className="err" role="alert" style={{ marginBottom: 10 }}>{error}</p> : null}
      <button className="btn btn-primary" style={{ width: "100%", height: 48 }} disabled={pending || !target.trim()}>
        {pending ? "Sending…" : channel === "phone" ? "Send OTP" : "Email me a code"}
      </button>
      <div className="or">or</div>
      <button type="button" className="gbtn" onClick={google} disabled={pending}>
        <span className="gmark" />
        Continue with Google
      </button>
      <p className="hint" style={{ marginTop: 14, textAlign: "center" }}>
        New here? Signing in with your {channel === "phone" ? "number" : "email"} creates your account.{" "}
        <button
          type="button"
          className="link"
          style={{ fontSize: 13 }}
          onClick={() => {
            setChannel(channel === "phone" ? "email" : "phone");
            setTarget("");
            setError(null);
          }}
        >
          Use {channel === "phone" ? "email" : "phone"} instead
        </button>
      </p>
    </form>
  );
}

function formatPhone(p: string) {
  const d = p.replace(/^\+91/, "");
  return `+91 ${d.slice(0, 5)} ${d.slice(5)}`;
}
