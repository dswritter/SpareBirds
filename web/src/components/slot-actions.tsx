"use client";

import { useEffect, useRef, useState, useTransition } from "react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { bookSlot, toggleLike } from "@/app/actions";
import { useApp, type SlotSummary } from "@/components/app-context";
import { Icon } from "@/components/icons";
import { withParam } from "@/lib/safe-next";

const BOOKED_COPY: Record<string, string> = {
  confirmed: "You're booked. Confirmation and reminders are on their way.",
  waitlisted: "The slot is full, so you're on the waitlist. We'll tell you if a seat opens.",
  applied: "Applied. The poster will confirm you soon.",
};

function currentUrl(pathname: string, search: URLSearchParams) {
  const qs = search.toString();
  return pathname + (qs ? `?${qs}` : "");
}

/** Book / Apply. Guests get the sign-in gate; the booking resumes after sign-in. */
export function BookButton({
  slot,
  mode,
  className = "btn btn-primary btn-sm",
  label,
  disabledReason,
}: {
  slot: SlotSummary;
  mode: "instant" | "approve";
  className?: string;
  label?: string;
  disabledReason?: string | null;
}) {
  const { viewer, openGate, toast } = useApp();
  const router = useRouter();
  const pathname = usePathname();
  const search = useSearchParams();
  const [pending, start] = useTransition();
  const text = label ?? (mode === "instant" ? "Book slot" : "Apply");

  if (viewer.isBusiness) return <span className="hint">Business accounts can&apos;t book slots</span>;
  if (disabledReason) return <span className="hint">{disabledReason}</span>;

  const onClick = () => {
    const here = withParam(currentUrl(pathname, new URLSearchParams(search.toString())), "slot", slot.id);
    if (!viewer.signedIn) {
      openGate({ action: mode === "instant" ? "book" : "apply", slot, next: withParam(here, "resume", `book.${slot.id}`) });
      return;
    }
    start(async () => {
      const res = await bookSlot(slot.id);
      if (!res.ok) {
        if (res.code === "AUTH_REQUIRED") {
          openGate({ action: "book", slot, next: withParam(here, "resume", `book.${slot.id}`) });
        } else toast(res.message, "bad");
        return;
      }
      toast(BOOKED_COPY[res.data?.status ?? ""] ?? "Done.");
      router.refresh();
    });
  };

  return (
    <button className={className} onClick={onClick} disabled={pending}>
      {pending ? "Booking…" : text}
    </button>
  );
}

const SAVED_KEY = "sparebirds.savedSlots";
function readSaved(): string[] {
  try {
    return JSON.parse(localStorage.getItem(SAVED_KEY) ?? "[]");
  } catch {
    return [];
  }
}
export function saveSlotLocally(id: string, on: boolean) {
  const set = new Set(readSaved());
  if (on) set.add(id);
  else set.delete(id);
  try {
    localStorage.setItem(SAVED_KEY, JSON.stringify([...set].slice(-200)));
  } catch {
    /* storage full or blocked */
  }
}

/**
 * Save a slot. There's no saved-slots table in the contract yet, so this is kept
 * in the browser for signed-in users (see the contract-gap notes).
 */
export function SaveButton({ slot }: { slot: SlotSummary }) {
  const { viewer, openGate, toast } = useApp();
  const pathname = usePathname();
  const search = useSearchParams();
  const [saved, setSaved] = useState(false);
  useEffect(() => {
    // Read browser-only state after hydration.
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setSaved(readSaved().includes(slot.id));
  }, [slot.id]);

  return (
    <button
      className="btn btn-ghost btn-sm"
      aria-pressed={saved}
      onClick={() => {
        if (!viewer.signedIn) {
          const here = withParam(currentUrl(pathname, new URLSearchParams(search.toString())), "slot", slot.id);
          openGate({ action: "save", slot, next: withParam(here, "resume", `save.${slot.id}`) });
          return;
        }
        saveSlotLocally(slot.id, !saved);
        setSaved(!saved);
        toast(saved ? "Removed from saved." : "Saved. Find it again from this browser.", "info");
      }}
    >
      <Icon name="bookmark" />
      {saved ? "Saved" : "Save"}
    </button>
  );
}

/** Post a slot: guests sign in first, then land on the form. */
export function PostSlotButton({ className = "btn btn-yellow btn-sm post-btn", label = "Post a slot" }: { className?: string; label?: string }) {
  const { viewer, openGate } = useApp();
  const router = useRouter();
  return (
    <button
      className={className}
      onClick={() => (viewer.signedIn ? router.push("/post") : openGate({ action: "post", next: "/post" }))}
    >
      <Icon name="plus" />
      {label}
    </button>
  );
}

/**
 * Finishes an action a guest started before signing in. The pending action
 * travels in the URL (?resume=book.<id>), so it survives the Google redirect too.
 */
export function Resumer() {
  const { viewer, toast } = useApp();
  const search = useSearchParams();
  const pathname = usePathname();
  const router = useRouter();
  const done = useRef<string | null>(null);
  const resume = search.get("resume");

  useEffect(() => {
    if (!resume || !viewer.signedIn || done.current === resume) return;
    done.current = resume;
    const [kind, id] = resume.split(".");
    const clean = withParam(currentUrl(pathname, new URLSearchParams(search.toString())), "resume", null);
    (async () => {
      if (kind === "book" && id) {
        if (viewer.isBusiness) toast("Business accounts can't book slots.", "info");
        else {
          const res = await bookSlot(id);
          if (res.ok) toast(BOOKED_COPY[res.data?.status ?? ""] ?? "Done.");
          else toast(res.message, res.code === "ALREADY_APPLIED" ? "info" : "bad");
        }
      } else if (kind === "save" && id) {
        saveSlotLocally(id, true);
        toast("Saved. Find it again from this browser.", "info");
      } else if (kind === "like" && id) {
        const res = await toggleLike(id, true);
        if (!res.ok) toast(res.message, "bad");
      }
      router.replace(clean, { scroll: false });
      router.refresh();
    })();
  }, [resume, viewer.signedIn, viewer.isBusiness, pathname, search, router, toast]);

  return null;
}
