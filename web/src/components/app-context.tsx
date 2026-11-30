"use client";

import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import { Board } from "@/components/ui";
import { Icon } from "@/components/icons";
import { SignInForm } from "@/components/sign-in-form";
import type { Category } from "@/lib/categories";
import { inr } from "@/lib/format";

export type GateAction = "book" | "apply" | "post" | "save" | "write" | "like" | "reply";

export type SlotSummary = {
  id: string;
  category: Category;
  startsAt: string;
  endsAt: string;
  title: string;
  posterName: string;
  pay: number;
  spotsLeft: number;
};

export type GateRequest = {
  action: GateAction;
  /** Where to land after sign-in. May carry ?resume=… so the action finishes there. */
  next: string;
  slot?: SlotSummary;
};

export type ViewerInfo = {
  configured: boolean;
  signedIn: boolean;
  userId: string | null;
  isBusiness: boolean;
  displayName: string | null;
};

type Toast = { id: number; text: string; tone: "ok" | "bad" | "info" };

type Ctx = {
  viewer: ViewerInfo;
  openGate: (req: GateRequest) => void;
  toast: (text: string, tone?: Toast["tone"]) => void;
};

const AppCtx = createContext<Ctx | null>(null);

export function useApp() {
  const ctx = useContext(AppCtx);
  if (!ctx) throw new Error("useApp must be used inside <AppProvider>");
  return ctx;
}

const GATE_COPY: Record<GateAction, { tag: string; title: string }> = {
  book: { tag: "One step before booking", title: "Sign in to book this slot" },
  apply: { tag: "One step before applying", title: "Sign in to apply" },
  post: { tag: "One step before posting", title: "Sign in to post a slot" },
  save: { tag: "One step before saving", title: "Sign in to save this slot" },
  write: { tag: "One step before writing", title: "Sign in to write a post" },
  like: { tag: "One step before liking", title: "Sign in to like posts" },
  reply: { tag: "One step before replying", title: "Sign in to reply" },
};

export function AppProvider({ viewer, children }: { viewer: ViewerInfo; children: ReactNode }) {
  const [gate, setGate] = useState<GateRequest | null>(null);
  const [toasts, setToasts] = useState<Toast[]>([]);
  const seq = useRef(0);

  const toast = useCallback((text: string, tone: Toast["tone"] = "ok") => {
    const id = ++seq.current;
    setToasts((t) => [...t.slice(-2), { id, text, tone }]);
    window.setTimeout(() => setToasts((t) => t.filter((x) => x.id !== id)), 4500);
  }, []);

  const value = useMemo(() => ({ viewer, openGate: setGate, toast }), [viewer, toast]);

  return (
    <AppCtx.Provider value={value}>
      {children}
      {gate ? <GateDialog req={gate} onClose={() => setGate(null)} /> : null}
      <div aria-live="polite" style={{ position: "fixed", left: 0, right: 0, bottom: 96, display: "grid", justifyItems: "center", gap: 8, zIndex: 60, pointerEvents: "none" }}>
        {toasts.map((t) => (
          <div key={t.id} className={`notice ${t.tone === "ok" ? "ok" : t.tone === "bad" ? "bad" : "info"}`} style={{ boxShadow: "var(--shadow)", maxWidth: 420, pointerEvents: "auto" }}>
            <Icon name={t.tone === "bad" ? "alert" : "check"} />
            <span>{t.text}</span>
          </div>
        ))}
      </div>
    </AppCtx.Provider>
  );
}

function GateDialog({ req, onClose }: { req: GateRequest; onClose: () => void }) {
  const copy = GATE_COPY[req.action];
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    const prev = document.activeElement as HTMLElement | null;
    ref.current?.querySelector<HTMLElement>("input, button:not(.close)")?.focus();
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
      if (e.key === "Tab" && ref.current) {
        const f = ref.current.querySelectorAll<HTMLElement>("button, input, a[href], [tabindex]:not([tabindex='-1'])");
        if (!f.length) return;
        const first = f[0];
        const last = f[f.length - 1];
        if (e.shiftKey && document.activeElement === first) {
          e.preventDefault();
          last.focus();
        } else if (!e.shiftKey && document.activeElement === last) {
          e.preventDefault();
          first.focus();
        }
      }
    };
    document.addEventListener("keydown", onKey);
    document.body.style.overflow = "hidden";
    return () => {
      document.removeEventListener("keydown", onKey);
      document.body.style.overflow = "";
      prev?.focus();
    };
  }, [onClose]);

  return (
    <div className="scrim" onClick={(e) => e.target === e.currentTarget && onClose()}>
      <div className="dialog" role="dialog" aria-modal="true" aria-labelledby="gate-t" ref={ref}>
        <button className="close" aria-label="Close" onClick={onClose}>
          <Icon name="x" />
        </button>
        <span className="tag muted">
          <Icon name="lock" />
          {copy.tag}
        </span>
        <h3 id="gate-t">{copy.title}</h3>
        <p className="muted" style={{ fontSize: 15 }}>
          We&apos;ll bring you straight back here{req.slot ? ", and the slot will still be selected" : ""}.
        </p>
        {req.slot ? (
          <div className="ctx">
            <Board category={req.slot.category} startsAt={req.slot.startsAt} endsAt={req.slot.endsAt} size="sm" day compact />
            <div style={{ minWidth: 0 }}>
              <b>{req.slot.title}</b>
              <span className="muted" style={{ fontSize: 13 }}>
                {req.slot.posterName} · {inr(req.slot.pay)} · {req.slot.spotsLeft > 0 ? `${req.slot.spotsLeft} spot${req.slot.spotsLeft === 1 ? "" : "s"} left` : "waitlist open"}
              </span>
            </div>
          </div>
        ) : (
          <div style={{ height: 14 }} />
        )}
        <SignInForm next={req.next} fromGate onSignedIn={onClose} />
        <div className="skip-row" style={{ marginTop: 12 }}>
          <button className="link" onClick={onClose}>
            Not now, keep exploring
          </button>
        </div>
      </div>
    </div>
  );
}
