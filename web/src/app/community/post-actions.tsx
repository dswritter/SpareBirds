"use client";

import { useEffect, useRef, useState, useTransition } from "react";
import { usePathname, useRouter, useSearchParams } from "next/navigation";
import { addReply, createPost, deletePost, toggleLike } from "@/app/actions";
import { useApp } from "@/components/app-context";
import { Icon } from "@/components/icons";
import { Avatar } from "@/components/ui";
import { POST_KINDS, POST_KIND_LABEL, type PostKind } from "@/lib/categories";
import { withParam } from "@/lib/safe-next";

function here(pathname: string, search: URLSearchParams) {
  const qs = search.toString();
  return pathname + (qs ? `?${qs}` : "");
}

export function LikeButton({ postId, liked, count }: { postId: string; liked: boolean; count: number }) {
  const { viewer, openGate, toast } = useApp();
  const pathname = usePathname();
  const search = useSearchParams();
  const router = useRouter();
  const [state, setState] = useState({ liked, count });
  const [pending, start] = useTransition();
  // eslint-disable-next-line react-hooks/set-state-in-effect
  useEffect(() => setState({ liked, count }), [liked, count]);
  return (
    <button
      aria-pressed={state.liked}
      aria-label={`${state.liked ? "Unlike" : "Like"}, ${state.count} likes`}
      disabled={pending}
      onClick={() => {
        if (!viewer.signedIn) {
          openGate({ action: "like", next: withParam(here(pathname, new URLSearchParams(search.toString())), "resume", `like.${postId}`) });
          return;
        }
        const nextLiked = !state.liked;
        setState({ liked: nextLiked, count: state.count + (nextLiked ? 1 : -1) });
        start(async () => {
          const res = await toggleLike(postId, nextLiked);
          if (!res.ok) {
            setState({ liked, count });
            toast(res.message, "bad");
          } else router.refresh();
        });
      }}
    >
      <Icon name="heart" />
      {state.count}
    </button>
  );
}

export function ReplyBox({ postId }: { postId: string }) {
  const { viewer, openGate, toast } = useApp();
  const pathname = usePathname();
  const search = useSearchParams();
  const router = useRouter();
  const [body, setBody] = useState("");
  const [pending, start] = useTransition();
  if (!viewer.signedIn) {
    return (
      <button
        className="btn btn-ghost btn-sm"
        onClick={() => openGate({ action: "reply", next: withParam(here(pathname, new URLSearchParams(search.toString())), "post", postId) })}
      >
        <Icon name="reply" />
        Sign in to reply
      </button>
    );
  }
  return (
    <form
      style={{ display: "flex", gap: 8, alignItems: "flex-start" }}
      onSubmit={(e) => {
        e.preventDefault();
        start(async () => {
          const res = await addReply(postId, body);
          if (!res.ok) return toast(res.message, "bad");
          setBody("");
          router.refresh();
        });
      }}
    >
      <label className="sr-only" htmlFor={`reply-${postId}`}>
        Write a reply
      </label>
      <input id={`reply-${postId}`} className="input" style={{ height: 40 }} maxLength={2000} placeholder="Write a reply…" value={body} onChange={(e) => setBody(e.target.value)} />
      <button className="btn btn-primary btn-sm" style={{ height: 40 }} disabled={pending || !body.trim()}>
        Reply
      </button>
    </form>
  );
}

export function DeletePostButton({ postId }: { postId: string }) {
  const { toast } = useApp();
  const router = useRouter();
  const [pending, start] = useTransition();
  return (
    <button
      aria-label="Delete post"
      disabled={pending}
      onClick={() => {
        if (!window.confirm("Delete this post? This can't be undone.")) return;
        start(async () => {
          const res = await deletePost(postId);
          if (!res.ok) return toast(res.message, "bad");
          toast("Post deleted.", "info");
          router.refresh();
        });
      }}
    >
      <Icon name="trash" />
      Delete
    </button>
  );
}

export type MySlotOption = { id: string; label: string };

/** "Share a story, a tip or a question…" composer, opened as a dialog. */
export function Composer({ mySlots, city, area }: { mySlots: MySlotOption[]; city: string | null; area: string | null }) {
  const { viewer, openGate, toast } = useApp();
  const router = useRouter();
  const search = useSearchParams();
  const [open, setOpen] = useState(search.get("compose") === "1" && viewer.signedIn);
  const [kind, setKind] = useState<PostKind>("story");
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const [linked, setLinked] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [pending, start] = useTransition();
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    ref.current?.querySelector<HTMLElement>("input")?.focus();
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [open]);

  const begin = () => (viewer.signedIn ? setOpen(true) : openGate({ action: "write", next: "/community?compose=1" }));

  return (
    <>
      <div className="composer">
        {viewer.userId ? <Avatar id={viewer.userId} name={viewer.displayName ?? "Me"} square={viewer.isBusiness} /> : <span className="avatar" aria-hidden="true"><Icon name="user" /></span>}
        <button className="fake" onClick={begin}>
          Share a story, a tip or a question…
        </button>
        <button className="btn btn-primary btn-sm" onClick={begin}>
          Write
        </button>
      </div>
      {open ? (
        <div className="scrim" onClick={(e) => e.target === e.currentTarget && setOpen(false)}>
          <div className="dialog" role="dialog" aria-modal="true" aria-labelledby="compose-t" ref={ref} style={{ width: 560 }}>
            <button className="close" aria-label="Close" onClick={() => setOpen(false)}>
              <Icon name="x" />
            </button>
            <h3 id="compose-t">Write a post</h3>
            <form
              style={{ marginTop: 14 }}
              onSubmit={(e) => {
                e.preventDefault();
                start(async () => {
                  setError(null);
                  const res = await createPost({ kind, title, body, linkedSlotId: linked || null, city, areaText: area });
                  if (!res.ok) return setError(res.message);
                  toast("Posted to Community.");
                  setOpen(false);
                  setTitle("");
                  setBody("");
                  setLinked("");
                  router.replace("/community");
                  router.refresh();
                });
              }}
            >
              <div className="field">
                <span className="lab" id="c-kind">
                  What is it?
                </span>
                <div className="catpick" role="group" aria-labelledby="c-kind">
                  {POST_KINDS.map((k) => (
                    <button type="button" key={k} className="chip" aria-pressed={kind === k} onClick={() => setKind(k)}>
                      {POST_KIND_LABEL[k]}
                    </button>
                  ))}
                </div>
              </div>
              <div className="field">
                <label htmlFor="c-title">Title</label>
                <input id="c-title" className="input" minLength={4} maxLength={160} required value={title} onChange={(e) => setTitle(e.target.value)} />
              </div>
              <div className="field">
                <label htmlFor="c-body">Say more (optional)</label>
                <textarea id="c-body" className="input" maxLength={4000} value={body} onChange={(e) => setBody(e.target.value)} />
              </div>
              {mySlots.length ? (
                <div className="field">
                  <label htmlFor="c-slot">Link one of your slots (optional)</label>
                  <select id="c-slot" className="input" value={linked} onChange={(e) => setLinked(e.target.value)}>
                    <option value="">No linked slot</option>
                    {mySlots.map((s) => (
                      <option key={s.id} value={s.id}>
                        {s.label}
                      </option>
                    ))}
                  </select>
                  <span className="hint">People can book it straight from your post.</span>
                </div>
              ) : null}
              {error ? <p className="err" role="alert" style={{ marginBottom: 10 }}>{error}</p> : null}
              <button className="btn btn-primary" style={{ width: "100%", height: 48 }} disabled={pending}>
                {pending ? "Posting…" : "Post"}
              </button>
            </form>
          </div>
        </div>
      ) : null}
    </>
  );
}
