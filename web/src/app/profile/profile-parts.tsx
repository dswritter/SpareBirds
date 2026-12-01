import Link from "next/link";
import { avatarUrl } from "@/lib/session";
import type { Supa } from "@/lib/supabase/server";
import { Icon } from "@/components/icons";
import { Avatar, Verified } from "@/components/ui";
import { monthYear, shortDate, shortName } from "@/lib/format";
import type { RpcReturns, Tables } from "@/lib/database.types";

export type Stats = RpcReturns<"profile_stats">[number] | null;

type ReviewRow = {
  id: string;
  rating: number;
  body: string | null;
  created_at: string;
  author: { id: string; display_name: string; is_business: boolean; business_name: string | null; avatar_path: string | null } | null;
  slot: { id: string; title: string; poster_id: string; starts_at: string } | null;
};

/** Reviews about a person, split by direction: from posters (about their work) and from people they hired. */
export async function loadReviews(sb: Supa, userId: string) {
  const { data } = await sb
    .from("reviews")
    .select("id, rating, body, created_at, author:profiles!reviews_author_id_fkey(id, display_name, is_business, business_name, avatar_path), slot:slots!reviews_slot_id_fkey(id, title, poster_id, starts_at)")
    .eq("subject_id", userId)
    .order("created_at", { ascending: false })
    .limit(30);
  const rows = (data ?? []) as unknown as ReviewRow[];
  return {
    fromPosters: rows.filter((r) => r.slot && r.author && r.slot.poster_id === r.author.id),
    fromHired: rows.filter((r) => r.slot && r.author && r.slot.poster_id !== r.author.id),
  };
}

export function ReviewList({ title, rows, empty }: { title: string; rows: ReviewRow[]; empty: string }) {
  return (
    <section className="panel">
      <h2 style={{ font: "700 17px/1.2 var(--ui)", marginBottom: 6 }}>{title}</h2>
      {rows.length === 0 ? <p className="muted" style={{ fontSize: 14.5, paddingTop: 6 }}>{empty}</p> : null}
      {rows.slice(0, 6).map((r) => {
        const a = r.author!;
        const name = a.is_business ? (a.business_name ?? a.display_name) : shortName(a.display_name);
        return (
          <div key={r.id} className="review">
            <div className="hd">
              <Avatar id={a.id} name={name} size="sm" square={a.is_business} src={avatarUrl(a.avatar_path)} href={`/u/${a.id}`} />
              <div style={{ minWidth: 0 }}>
                <b>{name}</b>
                <small>
                  {r.slot?.title} · {monthYear(r.slot?.starts_at ?? r.created_at)}
                </small>
              </div>
              <span className="stars">★ {r.rating.toFixed(1)}</span>
            </div>
            {r.body ? <p>{r.body}</p> : null}
          </div>
        );
      })}
    </section>
  );
}

export function ProfileTop({ p, userId, isSelf }: { p: Tables<"profiles">; userId: string; isSelf: boolean }) {
  const name = p.is_business ? (p.business_name ?? p.display_name) : isSelf ? p.display_name : shortName(p.display_name);
  const place = [p.home_area, p.city].filter(Boolean).join(", ");
  return (
    <div className="pf-top">
      <Avatar id={userId} name={name} square={p.is_business} src={avatarUrl(p.avatar_path)} />
      <div style={{ minWidth: 0 }}>
        <h1>{name}</h1>
        <p>
          {[place || null, p.is_business ? "business account" : `on SpareBirds since ${monthYear(p.created_at)}`].filter(Boolean).join(" · ")}
        </p>
        {p.id_verified ? <Verified label={p.is_business ? "Business verified" : "ID verified"} /> : null}
      </div>
    </div>
  );
}

export function StatsRow({ stats, isBusiness, extra }: { stats: Stats; isBusiness: boolean; extra?: { paidOnTime: number | null; regulars: number } }) {
  const rate = stats?.show_up_rate;
  if (isBusiness) {
    return (
      <div className="stats4">
        <div>
          <b>{stats?.slots_posted ?? 0}</b>
          <small>Slots posted</small>
        </div>
        <div>
          <b className="ok">{extra?.paidOnTime != null ? `${extra.paidOnTime}%` : "–"}</b>
          <small>Paid on time</small>
        </div>
        <div>
          <b>{stats?.rating_avg != null ? Number(stats.rating_avg).toFixed(1) : "–"}</b>
          <small>From workers</small>
        </div>
        <div>
          <b>{extra?.regulars ?? 0}</b>
          <small>Regulars</small>
        </div>
      </div>
    );
  }
  return (
    <div className="stats4">
      <div>
        <b className={rate != null && rate >= 90 ? "ok" : undefined}>{rate != null ? `${rate}%` : "New"}</b>
        <small>Show-up rate</small>
      </div>
      <div>
        <b>{stats?.slots_done ?? 0}</b>
        <small>Slots done</small>
      </div>
      <div>
        <b>{stats?.rating_avg != null ? Number(stats.rating_avg).toFixed(1) : "–"}</b>
        <small>Rating</small>
      </div>
      <div>
        <b>{stats?.slots_posted ?? 0}</b>
        <small>Slots posted</small>
      </div>
    </div>
  );
}

export function SkillChips({ p }: { p: Tables<"profiles"> }) {
  if (!p.skills.length && !p.languages.length) return <p className="hint">Nothing added yet.</p>;
  return (
    <div className="chips">
      {p.skills.map((s) => (
        <span key={s} className="chip">
          {s}
        </span>
      ))}
      {p.languages.length ? <span className="chip">{p.languages.join(" · ")}</span> : null}
    </div>
  );
}

export function SetRow({ icon, label, value, href }: { icon: Parameters<typeof Icon>[0]["name"]; label: string; value?: string; href?: string }) {
  const inner = (
    <>
      <Icon name={icon} className="i lead" />
      {label}
      <span className="v">
        {value}
        {href ? <Icon name="chev" /> : null}
      </span>
    </>
  );
  return href ? (
    <Link className="setrow" href={href}>
      {inner}
    </Link>
  ) : (
    <div className="setrow">{inner}</div>
  );
}

export function availabilitySummary(a: string) {
  const days = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];
  const full = days.filter((_, i) => a.slice(i * 3, i * 3 + 3) === "111");
  const evenings = days.filter((_, i) => a[i * 3 + 2] === "1" && a.slice(i * 3, i * 3 + 3) !== "111").length;
  const parts = [];
  if (full.length) parts.push(full.join(", "));
  if (evenings) parts.push(`${evenings} evening${evenings === 1 ? "" : "s"}`);
  return parts.join(", ") || (a.includes("1") ? "Some slots" : "Not set");
}

export { shortDate };
