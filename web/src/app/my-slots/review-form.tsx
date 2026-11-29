"use client";

import { useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { leaveReview } from "@/app/actions";
import { useApp } from "@/components/app-context";

/** Rate the other side of a completed slot (1–5 stars, optional note). Upserts. */
export function ReviewForm({ slotId, subjectId, subjectName }: { slotId: string; subjectId: string; subjectName: string }) {
  const [open, setOpen] = useState(false);
  const [rating, setRating] = useState(5);
  const [body, setBody] = useState("");
  const [pending, start] = useTransition();
  const { toast } = useApp();
  const router = useRouter();

  if (!open)
    return (
      <button className="btn btn-ghost btn-sm" onClick={() => setOpen(true)}>
        Rate {subjectName}
      </button>
    );

  return (
    <form
      style={{ display: "grid", gap: 8, width: "100%", maxWidth: 360 }}
      onSubmit={(e) => {
        e.preventDefault();
        start(async () => {
          const res = await leaveReview(slotId, subjectId, rating, body);
          if (!res.ok) return toast(res.message, "bad");
          toast("Thanks, your review is saved.");
          setOpen(false);
          router.refresh();
        });
      }}
    >
      <div role="radiogroup" aria-label={`Rating for ${subjectName}`} style={{ display: "flex", gap: 4 }}>
        {[1, 2, 3, 4, 5].map((n) => (
          <button
            type="button"
            key={n}
            role="radio"
            aria-checked={rating === n}
            aria-label={`${n} star${n === 1 ? "" : "s"}`}
            onClick={() => setRating(n)}
            style={{ fontSize: 22, color: n <= rating ? "var(--mustard)" : "var(--line-2)", lineHeight: 1 }}
          >
            ★
          </button>
        ))}
      </div>
      <textarea className="input" style={{ minHeight: 70 }} maxLength={600} placeholder="What went well? (optional)" value={body} onChange={(e) => setBody(e.target.value)} />
      <div style={{ display: "flex", gap: 8 }}>
        <button className="btn btn-primary btn-sm" disabled={pending}>
          {pending ? "Saving…" : "Save review"}
        </button>
        <button type="button" className="btn btn-ghost btn-sm" onClick={() => setOpen(false)}>
          Cancel
        </button>
      </div>
    </form>
  );
}
