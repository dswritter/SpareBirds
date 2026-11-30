import Link from "next/link";
import { Icon } from "@/components/icons";
import { avatarColour, CATEGORY_LABEL, type Category } from "@/lib/categories";
import { boardLabel, initials } from "@/lib/format";

// Small presentational pieces shared by server and client components.

export function Board({
  category,
  startsAt,
  endsAt,
  size,
  day,
  compact,
  text,
}: {
  category: Category;
  startsAt?: string;
  endsAt?: string;
  size?: "sm" | "lg" | "xl";
  day?: boolean;
  compact?: boolean;
  text?: string;
}) {
  const label = text ?? (startsAt && endsAt ? boardLabel(startsAt, endsAt, { day, compact }) : "");
  return <span className={`board c-${category}${size ? ` ${size}` : ""}`}>{label}</span>;
}

export function Cat({ category }: { category: Category }) {
  return <span className={`cat c-${category}`}>{CATEGORY_LABEL[category]}</span>;
}

export function Avatar({
  id,
  name,
  square,
  size,
  src,
  href,
}: {
  id: string;
  name: string;
  square?: boolean;
  size?: "sm" | "xs";
  src?: string | null;
  href?: string;
}) {
  const colour = avatarColour(id);
  const style = { ["--c" as string]: colour, color: colour === "var(--mustard)" ? "var(--yellow-ink)" : undefined };
  const cls = `avatar${square ? " sq" : ""}${size ? ` ${size}` : ""}`;
  const inner = src ? (
    // Avatars live in a public Supabase bucket; next/image would need a remote pattern per project.
    // eslint-disable-next-line @next/next/no-img-element
    <img src={src} alt="" />
  ) : (
    initials(name)
  );
  if (href)
    return (
      <Link href={href} className={cls} style={style} aria-label={name}>
        {inner}
      </Link>
    );
  return (
    <span className={cls} style={style} aria-hidden="true">
      {inner}
    </span>
  );
}

export function Verified({ label = "verified" }: { label?: string }) {
  return (
    <span className="verified">
      <Icon name="shield" />
      {label}
    </span>
  );
}

export function BizTag() {
  return <span className="tag biz">Business</span>;
}

export function SeatFill({ seats, taken, small }: { seats: number; taken: number; small?: boolean }) {
  const shown = Math.min(seats, 12);
  return (
    <div className={`fill${small ? " sm" : ""}`} role="img" aria-label={`${taken} of ${seats} seats filled`}>
      {Array.from({ length: shown }, (_, i) => (
        <i key={i} className={i < taken ? "on" : undefined} />
      ))}
      {seats > shown ? <span className="hint">+{seats - shown}</span> : null}
    </div>
  );
}

export function ShowUpRate({ rate }: { rate: number | null }) {
  if (rate == null) return <span className="tag muted">No history yet</span>;
  const cls = rate >= 90 ? "" : rate >= 70 ? "mid" : "low";
  return (
    <div className="rate">
      <span className="bar">
        <i className={cls || undefined} style={{ width: `${Math.max(4, rate)}%` }} />
      </span>
      <b>{Math.round(rate)}%</b>
    </div>
  );
}

export function NotConfigured({ what }: { what?: string }) {
  return (
    <div className="panel empty">
      <Icon name="alert" />
      <h3>Backend not configured</h3>
      <p>
        {what ? `${what} needs` : "This needs"} the Supabase project. Add <code>NEXT_PUBLIC_SUPABASE_URL</code> and{" "}
        <code>NEXT_PUBLIC_SUPABASE_ANON_KEY</code> to <code>web/.env.local</code> (see <code>docs/setup.md</code>), then
        restart the dev server.
      </p>
    </div>
  );
}

export function LoadError({ message }: { message: string }) {
  return (
    <div className="notice bad" role="alert">
      <Icon name="alert" />
      <span>{message}</span>
    </div>
  );
}
