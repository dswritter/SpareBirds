import type { Metadata } from "next";
import Link from "next/link";
import { getViewer, avatarUrl } from "@/lib/session";
import { Icon } from "@/components/icons";
import { Avatar, BizTag, Board, LoadError, NotConfigured } from "@/components/ui";
import { BookButton } from "@/components/slot-actions";
import { POST_KINDS, POST_KIND_CLASS, POST_KIND_LABEL, POST_KIND_PLURAL, type Category, type PostKind } from "@/lib/categories";
import { errorCode, friendly } from "@/lib/errors";
import { boardLabel, daysAgoIso, inr, relativeTime, shortDate, shortName } from "@/lib/format";
import type { Enums, SlotDetails } from "@/lib/database.types";
import { Composer, DeletePostButton, LikeButton, ReplyBox, type MySlotOption } from "./post-actions";

export const metadata: Metadata = { title: "Community" };

type SP = Record<string, string | string[] | undefined>;
const one = (v: string | string[] | undefined) => (Array.isArray(v) ? v[0] : v);

type Author = { id: string; display_name: string; is_business: boolean; business_name: string | null; home_area: string | null; avatar_path: string | null };
type LinkedSlot = {
  id: string;
  title: string;
  category: Category;
  starts_at: string;
  ends_at: string;
  area_text: string | null;
  city: string | null;
  pay_per_person: number;
  seats: number;
  status: Enums<"slot_status">;
  booking_mode: Enums<"booking_mode">;
};
type PostRow = {
  id: string;
  kind: PostKind;
  title: string;
  body: string | null;
  city: string | null;
  area_text: string | null;
  created_at: string;
  author_id: string;
  author: Author | null;
  linked: LinkedSlot | null;
  post_likes: { count: number }[];
  post_replies: { count: number }[];
};

const POST_SELECT =
  "id, kind, title, body, city, area_text, created_at, author_id, author:profiles!community_posts_author_id_fkey(id, display_name, is_business, business_name, home_area, avatar_path), linked:slots!community_posts_linked_slot_id_fkey(id, title, category, starts_at, ends_at, area_text, city, pay_per_person, seats, status, booking_mode), post_likes(count), post_replies(count)";

export default async function CommunityPage({ searchParams }: PageProps<"/community">) {
  const sp: SP = await searchParams;
  const kindParam = one(sp.kind);
  const kind = (POST_KINDS as string[]).includes(kindParam ?? "") ? (kindParam as PostKind) : null;
  const where = one(sp.where) === "area" ? "area" : "city";
  const openPost = one(sp.post) ?? null;
  const viewer = await getViewer();
  const area = viewer.profile?.home_area ?? "Koramangala";
  const city = viewer.profile?.city ?? "Bengaluru";

  const href = (patch: Record<string, string | null>) => {
    const p = new URLSearchParams();
    const m = { kind, where: where === "area" ? "area" : null, post: null as string | null, ...patch };
    for (const [k, v] of Object.entries(m)) if (v) p.set(k, v);
    const qs = p.toString();
    return `/community${qs ? `?${qs}` : ""}`;
  };

  const filters = (
    <nav className="cm-filters" aria-label="Community filters">
      <Link href={href({ kind: null })} aria-current={!kind ? "true" : undefined}>
        <Icon name="chat" />
        Everything
      </Link>
      {POST_KINDS.map((k) => (
        <Link key={k} href={href({ kind: k })} className={POST_KIND_CLASS[k]} aria-current={kind === k ? "true" : undefined}>
          <span className="k" />
          {POST_KIND_PLURAL[k]}
        </Link>
      ))}
      <div className="gl">Where</div>
      <Link href={href({ where: "area" })} aria-current={where === "area" ? "true" : undefined}>
        <Icon name="pin" />
        {area}
      </Link>
      <Link href={href({ where: null })} aria-current={where === "city" ? "true" : undefined}>
        <Icon name="globe" />
        All of {city}
      </Link>
    </nav>
  );
  const chipRow = (
    <div className="hscroll" role="group" aria-label="Post kinds">
      <Link className="chip" aria-current={!kind ? "true" : undefined} href={href({ kind: null })} style={!kind ? { background: "var(--board)", color: "#fff", boxShadow: "none" } : undefined}>
        Everything
      </Link>
      {POST_KINDS.map((k) => (
        <Link key={k} className={`chip dot ${POST_KIND_CLASS[k]}`} href={href({ kind: k })} aria-current={kind === k ? "true" : undefined} style={kind === k ? { background: "var(--board)", color: "#fff", boxShadow: "none" } : undefined}>
          {POST_KIND_PLURAL[k]}
        </Link>
      ))}
    </div>
  );

  if (!viewer.configured) {
    return (
      <div className="cm-grid">
        {filters}
        <section>
          {chipRow}
          <NotConfigured what="Community" />
        </section>
        <SideColumn top={[]} />
      </div>
    );
  }

  const sb = viewer.supabase;
  let q = sb.from("community_posts").select(POST_SELECT).order("created_at", { ascending: false }).limit(30);
  if (kind) q = q.eq("kind", kind);
  if (where === "area") q = q.ilike("area_text", area);
  else q = q.or(`city.is.null,city.ilike.${city.replace(/[,()]/g, "")}`);
  const weekAgo = daysAgoIso(7);
  const [{ data, error }, { data: weekData }] = await Promise.all([
    q,
    sb.from("community_posts").select("id, kind, title, author:profiles!community_posts_author_id_fkey(id, display_name, is_business, business_name), post_likes(count)").gte("created_at", weekAgo).limit(100),
  ]);
  const posts = (data ?? []) as unknown as PostRow[];

  // Most helpful this week: by likes.
  type WeekRow = { id: string; kind: PostKind; title: string; author: Author | null; post_likes: { count: number }[] };
  const top = ((weekData ?? []) as unknown as WeekRow[])
    .map((p) => ({ ...p, likes: p.post_likes?.[0]?.count ?? 0 }))
    .filter((p) => p.likes > 0)
    .sort((a, b) => b.likes - a.likes)
    .slice(0, 3);

  // Viewer's likes, author stats, linked-slot fill, open replies, own slots for linking.
  const ids = posts.map((p) => p.id);
  const authorIds = [...new Set(posts.map((p) => p.author_id))];
  const linkedIds = [...new Set(posts.map((p) => p.linked?.id).filter(Boolean) as string[])];
  const [likesRes, statsList, linkedList, repliesRes, mySlotsRes] = await Promise.all([
    viewer.user && ids.length ? sb.from("post_likes").select("post_id").eq("user_id", viewer.user.id).in("post_id", ids) : Promise.resolve({ data: [] as { post_id: string }[] }),
    Promise.all(authorIds.map(async (id) => [id, (await sb.rpc("profile_stats", { p_user_id: id })).data?.[0] ?? null] as const)),
    Promise.all(linkedIds.map(async (id) => [id, (await sb.rpc("slot_details", { p_slot_id: id })).data as unknown as SlotDetails | null] as const)),
    openPost && /^[0-9a-f-]{36}$/i.test(openPost)
      ? sb
          .from("post_replies")
          .select("id, body, created_at, author:profiles!post_replies_author_id_fkey(id, display_name, is_business, business_name, avatar_path)")
          .eq("post_id", openPost)
          .order("created_at")
          .limit(100)
      : Promise.resolve({ data: [] }),
    viewer.user
      ? sb.from("slots").select("id, title, starts_at, ends_at, category").eq("poster_id", viewer.user.id).in("status", ["open", "full"]).gt("starts_at", new Date().toISOString()).order("starts_at").limit(20)
      : Promise.resolve({ data: [] }),
  ]);
  const liked = new Set((likesRes.data ?? []).map((l) => l.post_id));
  const stats = new Map(statsList);
  const linkedDetails = new Map(linkedList);
  type Reply = { id: string; body: string; created_at: string; author: (Author & { business_name: string | null }) | null };
  const replies = (repliesRes.data ?? []) as unknown as Reply[];
  const mySlots: MySlotOption[] = ((mySlotsRes.data ?? []) as { id: string; title: string; starts_at: string; ends_at: string }[]).map((s) => ({
    id: s.id,
    label: `${shortDate(s.starts_at)} ${boardLabel(s.starts_at, s.ends_at)} · ${s.title}`,
  }));

  const authorName = (a: Author | null) => (a ? (a.is_business ? (a.business_name ?? a.display_name) : shortName(a.display_name)) : "Someone");

  return (
    <div className="cm-grid">
      {filters}
      <section aria-label="Posts">
        {chipRow}
        <Composer mySlots={mySlots} city={viewer.profile?.city ?? null} area={viewer.profile?.home_area ?? null} />
        {error ? <LoadError message={friendly(errorCode(error))} /> : null}
        {posts.length === 0 && !error ? (
          <div className="panel empty">
            <span className="board c-events">BE THE FIRST</span>
            <h3>No posts here yet</h3>
            <p>Share how a slot went, a tip for first-timers, a thank-you, or ask the community a question.</p>
          </div>
        ) : null}
        {posts.map((p) => {
          const a = p.author;
          const st = stats.get(p.author_id);
          const sub = a?.is_business
            ? [a.home_area, st ? `${st.slots_posted} slots posted` : null].filter(Boolean).join(" · ")
            : [st?.slots_done ? `${st.slots_done} slots` : null, st?.show_up_rate != null ? `${st.show_up_rate}% show-up` : null, relativeTime(p.created_at)].filter(Boolean).join(" · ");
          const likes = p.post_likes?.[0]?.count ?? 0;
          const replyCount = p.post_replies?.[0]?.count ?? 0;
          const ls = p.linked;
          const ld = ls ? linkedDetails.get(ls.id) : null;
          const spotsLeft = ls ? Math.max(0, ls.seats - (ld?.seats_taken ?? 0)) : 0;
          const isOpen = openPost === p.id;
          const linkedBookable = ls && ["open", "full"].includes(ls.status) && new Date(ls.starts_at) > new Date();
          return (
            <article key={p.id} className="post" id={`post-${p.id}`}>
              <div className="hd">
                {a ? <Avatar id={a.id} name={authorName(a)} square={a.is_business} src={avatarUrl(a.avatar_path)} href={`/u/${a.id}`} /> : null}
                <div style={{ minWidth: 0 }}>
                  <b>
                    {authorName(a)} {a?.is_business ? <BizTag /> : null}
                  </b>
                  <small>{sub || relativeTime(p.created_at)}</small>
                </div>
                <span className={`kind ${POST_KIND_CLASS[p.kind]}`}>{POST_KIND_LABEL[p.kind]}</span>
              </div>
              <h4>{p.title}</h4>
              {p.body ? <p>{p.body}</p> : null}
              {ls ? (
                <div className="linked">
                  <Board category={ls.category} startsAt={ls.starts_at} endsAt={ls.ends_at} day />
                  <div className="grow">
                    <b>{ls.title}</b>
                    <span className="muted" style={{ fontSize: 13 }}>
                      {[ls.area_text, inr(ls.pay_per_person), linkedBookable ? (spotsLeft ? `${spotsLeft} spot${spotsLeft === 1 ? "" : "s"} left` : "full · waitlist") : "closed"].filter(Boolean).join(" · ")}
                    </span>
                  </div>
                  {linkedBookable && ld && !ld.is_mine && !ld.my_application ? (
                    <BookButton
                      slot={{ id: ls.id, category: ls.category, startsAt: ls.starts_at, endsAt: ls.ends_at, title: ls.title, posterName: authorName(a), pay: ls.pay_per_person, spotsLeft }}
                      mode={ls.booking_mode}
                    />
                  ) : ld?.my_application ? (
                    <span className="tag ok">You&apos;re in</span>
                  ) : null}
                </div>
              ) : null}
              <div className="ft">
                <LikeButton postId={p.id} liked={liked.has(p.id)} count={likes} />
                <Link href={isOpen ? href({}) : `${href({ post: p.id })}#post-${p.id}`} scroll={false} aria-expanded={isOpen}>
                  <Icon name="reply" />
                  {replyCount} {replyCount === 1 ? "reply" : "replies"}
                </Link>
                {viewer.user?.id === p.author_id ? <DeletePostButton postId={p.id} /> : null}
              </div>
              {isOpen ? (
                <div className="replies">
                  {replies.map((r) => (
                    <div key={r.id} className="reply">
                      {r.author ? <Avatar id={r.author.id} name={authorName(r.author)} size="sm" square={r.author.is_business} src={avatarUrl(r.author.avatar_path)} /> : null}
                      <div>
                        <b>{authorName(r.author)}</b> <span className="muted" style={{ fontSize: 13 }}>{relativeTime(r.created_at)}</span>
                        <p>{r.body}</p>
                      </div>
                    </div>
                  ))}
                  <ReplyBox postId={p.id} />
                </div>
              ) : null}
            </article>
          );
        })}
      </section>
      <SideColumn top={top.map((t) => ({ id: t.id, title: t.title, sub: `${POST_KIND_LABEL[t.kind]} · ${authorName(t.author)} · ${t.likes} like${t.likes === 1 ? "" : "s"}` }))} />
    </div>
  );
}

function SideColumn({ top }: { top: { id: string; title: string; sub: string }[] }) {
  return (
    <aside className="side">
      <div className="panel">
        <h5>Most helpful this week</h5>
        {top.length ? (
          top.map((t, i) => (
            <div key={t.id} className="item">
              <span className="rank">{i + 1}</span>
              <div>
                <b>{t.title}</b>
                <small>{t.sub}</small>
              </div>
            </div>
          ))
        ) : (
          <p className="muted" style={{ fontSize: 14.5 }}>
            Posts people like most this week show up here.
          </p>
        )}
      </div>
      <div className="panel" style={{ marginTop: 20 }}>
        <h5>Your earnings moved</h5>
        <p className="muted" style={{ fontSize: 14.5 }}>
          Earnings, payouts and your show-up rate are now in{" "}
          <Link className="link" href="/profile">
            Profile
          </Link>
          .
        </p>
      </div>
    </aside>
  );
}
