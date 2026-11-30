"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { markAttendance } from "@/app/actions";
import { useApp } from "@/components/app-context";
import type { Enums } from "@/lib/database.types";

/** After a slot starts: mark each confirmed person as showed up (with how they were paid) or no-show. */
export function AttendanceControls({ applicationId, name }: { applicationId: string; name: string }) {
  const [step, setStep] = useState<"idle" | "pay">("idle");
  const [pending, start] = useTransition();
  const { toast } = useApp();
  const router = useRouter();

  const run = (attended: boolean, payment: Enums<"payment_status"> = "unpaid") =>
    start(async () => {
      const res = await markAttendance(applicationId, attended, payment);
      if (!res.ok) return toast(res.message, "bad");
      toast(attended ? `${name} marked as completed.` : `${name} marked as a no-show.`, attended ? "ok" : "info");
      setStep("idle");
      router.refresh();
    });

  if (step === "pay")
    return (
      <div className="rowact" role="group" aria-label={`How was ${name} paid?`}>
        <button className="btn btn-primary btn-sm" disabled={pending} onClick={() => run(true, "paid_upi")}>
          Paid by UPI
        </button>
        <button className="btn btn-primary btn-sm" disabled={pending} onClick={() => run(true, "paid_cash")}>
          Paid cash
        </button>
        <button className="btn btn-ghost btn-sm" disabled={pending} onClick={() => run(true, "unpaid")}>
          Not paid yet
        </button>
        <button className="btn btn-ghost btn-sm" disabled={pending} onClick={() => setStep("idle")}>
          Back
        </button>
      </div>
    );

  return (
    <div className="rowact">
      <button className="btn btn-primary btn-sm" disabled={pending} onClick={() => setStep("pay")}>
        Showed up
      </button>
      <button
        className="btn btn-danger btn-sm"
        disabled={pending}
        onClick={() => {
          if (window.confirm(`Mark ${name} as a no-show? This lowers their show-up rate.`)) run(false);
        }}
      >
        No-show
      </button>
    </div>
  );
}
