"use client";

import { useTransition, type ReactNode } from "react";
import { useRouter } from "next/navigation";
import { useApp } from "@/components/app-context";
import type { ActionResult } from "@/lib/errors";

/**
 * Runs a bound Server Action, shows friendly copy for error codes and refreshes
 * the server-rendered page on success. AUTH_REQUIRED opens the sign-in gate.
 */
export function ActButton({
  action,
  children,
  className = "btn btn-ghost btn-sm",
  confirm,
  okText,
  pendingText,
  next,
}: {
  action: () => Promise<ActionResult<unknown>>;
  children: ReactNode;
  className?: string;
  confirm?: string;
  okText?: string;
  pendingText?: string;
  next?: string;
}) {
  const [pending, start] = useTransition();
  const router = useRouter();
  const { toast, openGate } = useApp();
  return (
    <button
      className={className}
      disabled={pending}
      onClick={() => {
        if (confirm && !window.confirm(confirm)) return;
        start(async () => {
          const res = await action();
          if (!res.ok) {
            if (res.code === "AUTH_REQUIRED") openGate({ action: "book", next: next ?? window.location.pathname + window.location.search });
            else toast(res.message, "bad");
            return;
          }
          if (okText) toast(okText);
          router.refresh();
        });
      }}
    >
      {pending ? (pendingText ?? "Working…") : children}
    </button>
  );
}
