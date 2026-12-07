"use client";

import { useEffect, useRef, useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { markThreadRead, sendMessage, type ChatMessage } from "@/app/actions";
import { realtimeClient } from "@/lib/supabase/realtime";
import type { RealtimeAuth } from "@/components/live";

const clockTime = (iso: string) =>
  new Date(iso).toLocaleTimeString("en-IN", { hour: "numeric", minute: "2-digit", hour12: true, timeZone: "Asia/Kolkata" });
const dayKey = (iso: string) => new Date(iso).toLocaleDateString("en-CA", { timeZone: "Asia/Kolkata" });
const dayName = (iso: string) => {
  const k = dayKey(iso);
  if (k === dayKey(new Date().toISOString())) return "Today";
  if (k === dayKey(new Date(Date.now() - 86400000).toISOString())) return "Yesterday";
  return new Date(iso).toLocaleDateString("en-IN", { weekday: "short", day: "numeric", month: "short", timeZone: "Asia/Kolkata" });
};

/** One conversation: history from the server, new messages live, a composer that sends without a page reload. */
export function Thread({
  applicationId,
  meId,
  initial,
  auth,
  closed,
  otherName,
}: {
  applicationId: string;
  meId: string;
  initial: ChatMessage[];
  auth: RealtimeAuth;
  closed: boolean;
  otherName: string;
}) {
  const router = useRouter();
  const [messages, setMessages] = useState<ChatMessage[]>(initial);
  const [text, setText] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [pending, start] = useTransition();
  const endRef = useRef<HTMLDivElement>(null);

  const add = (m: ChatMessage) => setMessages((cur) => (cur.some((x) => x.id === m.id) ? cur : [...cur, m]));

  // Opening the thread marks it read; the action refreshes the unread badges.
  useEffect(() => {
    void markThreadRead(applicationId).then(() => router.refresh());
  }, [applicationId, router]);

  useEffect(() => {
    if (!auth) return;
    const sb = realtimeClient(auth.url, auth.anonKey, auth.accessToken);
    const ch = sb
      .channel(`thread:${applicationId}`)
      .on("postgres_changes", { event: "INSERT", schema: "public", table: "messages", filter: `application_id=eq.${applicationId}` }, (payload) => {
        add(payload.new as ChatMessage);
        if ((payload.new as ChatMessage).sender_id !== meId) void markThreadRead(applicationId);
      })
      .subscribe();
    return () => {
      sb.removeChannel(ch);
    };
  }, [auth, applicationId, meId]);

  useEffect(() => {
    endRef.current?.scrollIntoView({ block: "end" });
  }, [messages.length]);

  const send = () => {
    const body = text.trim();
    if (!body || pending) return;
    setError(null);
    start(async () => {
      const res = await sendMessage(applicationId, body);
      if (!res.ok) return setError(res.message);
      if (res.data) add(res.data.message);
      setText("");
    });
  };

  return (
    <>
      <div className="chatlog" role="log" aria-live="polite" aria-label={`Conversation with ${otherName}`}>
        {messages.length === 0 ? <p className="empty">No messages yet. Say hello to {otherName}.</p> : null}
        {messages.map((m, i) => {
          const newDay = i === 0 || dayKey(m.created_at) !== dayKey(messages[i - 1].created_at);
          return (
            <div key={m.id}>
              {newDay ? <div className="chatday">{dayName(m.created_at)}</div> : null}
              <div className={`bubble ${m.sender_id === meId ? "me" : "them"}`}>
                <p>{m.body}</p>
                <time dateTime={m.created_at}>{clockTime(m.created_at)}</time>
              </div>
            </div>
          );
        })}
        <div ref={endRef} />
      </div>
      {closed ? (
        <p className="hint chatclosed">This booking has ended, so the conversation is read-only.</p>
      ) : (
        <form
          className="composer"
          onSubmit={(e) => {
            e.preventDefault();
            send();
          }}
        >
          <textarea
            className="input"
            rows={1}
            maxLength={1000}
            placeholder={`Message ${otherName}`}
            aria-label="Message"
            value={text}
            onChange={(e) => setText(e.target.value)}
            onKeyDown={(e) => {
              if (e.key === "Enter" && !e.shiftKey) {
                e.preventDefault();
                send();
              }
            }}
          />
          <button className="btn btn-primary" disabled={pending || !text.trim()}>
            {pending ? "Sending…" : "Send"}
          </button>
        </form>
      )}
      {error ? (
        <p className="err" role="alert">
          {error}
        </p>
      ) : null}
    </>
  );
}
