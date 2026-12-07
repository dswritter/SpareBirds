import type { Metadata } from "next";
import Link from "next/link";
import { getViewer, avatarUrl } from "@/lib/session";
import { NotConfigured, Avatar } from "@/components/ui";
import { SignInForm } from "@/components/sign-in-form";
import { Icon } from "@/components/icons";
import { relativeTime } from "@/lib/format";
import { getSupabaseConfig } from "@/lib/env";
import type { RealtimeAuth } from "@/components/live";
import type { ChatMessage } from "@/app/actions";
import { Thread } from "./thread";

export const metadata: Metadata = { title: "Messages" };

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export default async function MessagesPage({ searchParams }: PageProps<"/messages">) {
  const viewer = await getViewer();
  if (!viewer.configured) {
    return (
      <div className="narrow">
        <NotConfigured what="Messages" />
      </div>
    );
  }
  if (!viewer.user) {
    return (
      <div className="narrow">
        <div className="panel">
          <h1 className="m-title">Messages</h1>
          <p className="muted" style={{ marginBottom: 16 }}>
            Sign in to chat with the people you book or hire.
          </p>
          <SignInForm next="/messages" />
        </div>
      </div>
    );
  }

  const sp = await searchParams;
  const tRaw = Array.isArray(sp.t) ? sp.t[0] : sp.t;
  const { data: threadRows } = await viewer.supabase.rpc("my_threads");
  const threads = threadRows ?? [];
  const active = tRaw && UUID.test(tRaw) ? threads.find((t) => t.application_id === tRaw) : undefined;

  let messages: ChatMessage[] = [];
  let realtime: RealtimeAuth = null;
  if (active) {
    const cfg = getSupabaseConfig();
    const [{ data }, { data: sess }] = await Promise.all([
      viewer.supabase.from("messages").select("id, application_id, sender_id, body, created_at").eq("application_id", active.application_id).order("created_at", { ascending: true }).limit(300),
      viewer.supabase.auth.getSession(),
    ]);
    messages = data ?? [];
    if (cfg && sess.session) realtime = { url: cfg.url, anonKey: cfg.anonKey, accessToken: sess.session.access_token };
  }

  return (
    <div className={`msgs ${active ? "has-thread" : ""}`}>
      <aside className="msglist panel" aria-label="Conversations">
        <h1 className="m-title" style={{ marginTop: 0 }}>
          Messages
        </h1>
        {threads.length === 0 ? (
          <div className="empty">
            <p>No conversations yet. Once you book or apply for a slot, or someone applies to yours, you can chat here.</p>
            <Link href="/" className="btn btn-primary" style={{ marginTop: 12 }}>
              <Icon name="compass" />
              Explore slots
            </Link>
          </div>
        ) : (
          threads.map((t) => (
            <Link
              key={t.application_id}
              href={`/messages?t=${t.application_id}`}
              className="msgrow"
              aria-current={t.application_id === active?.application_id ? "true" : undefined}
            >
              <Avatar id={t.other_id} name={t.other_name} square={t.other_is_business} src={avatarUrl(t.other_avatar)} size="sm" />
              <span className="msgtxt">
                <b>{t.other_name}</b>
                <small className="slotname">{t.slot_title}</small>
                <small className={t.unread ? "preview unread" : "preview"}>
                  {t.last_body ? `${t.last_sender_id === viewer.user.id ? "You: " : ""}${t.last_body}` : "No messages yet"}
                </small>
              </span>
              <span className="msgmeta">
                {t.last_at ? <time>{relativeTime(t.last_at)}</time> : null}
                {t.unread ? <i className="unreadn">{t.unread > 9 ? "9+" : t.unread}</i> : null}
              </span>
            </Link>
          ))
        )}
      </aside>
      <section className="msgpane panel" aria-label="Conversation">
        {active ? (
          <>
            <div className="msghead">
              <Link href="/messages" className="msgback" aria-label="Back to all conversations">
                <Icon name="x" />
              </Link>
              <Avatar id={active.other_id} name={active.other_name} square={active.other_is_business} src={avatarUrl(active.other_avatar)} size="sm" />
              <span>
                <b>{active.other_name}</b>
                <small className="muted" style={{ display: "block" }}>
                  <Link href={`/my-slots?view=${active.i_am_poster ? "posted" : "applied"}&slot=${active.slot_id}`}>{active.slot_title}</Link>
                </small>
              </span>
            </div>
            <Thread
              key={active.application_id}
              applicationId={active.application_id}
              meId={viewer.user.id}
              initial={messages}
              auth={realtime}
              closed={!["applied", "confirmed", "waitlisted", "completed"].includes(active.status)}
              otherName={active.other_name.split(" ")[0] ?? active.other_name}
            />
          </>
        ) : (
          <div className="empty">
            <Icon name="msg" />
            <p>Pick a conversation to read it and reply.</p>
          </div>
        )}
      </section>
    </div>
  );
}
