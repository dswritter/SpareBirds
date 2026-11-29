import Link from "next/link";
import { Icon } from "@/components/icons";
import { Avatar, BizTag, Board, Cat, Verified } from "@/components/ui";
import { BookButton } from "@/components/slot-actions";
import { distanceLabel, durationLabel, inr, shortName } from "@/lib/format";
import type { NearbySlot } from "@/lib/database.types";
import type { SlotSummary } from "@/components/app-context";

export function toSummary(s: {
  id: string;
  category: NearbySlot["category"];
  starts_at: string;
  ends_at: string;
  title: string;
  pay_per_person: number;
  seats: number;
  seats_taken: number;
  posterName: string;
}): SlotSummary {
  return {
    id: s.id,
    category: s.category,
    startsAt: s.starts_at,
    endsAt: s.ends_at,
    title: s.title,
    posterName: s.posterName,
    pay: s.pay_per_person,
    spotsLeft: Math.max(0, s.seats - s.seats_taken),
  };
}

export function SlotCard({ s, selected, href }: { s: NearbySlot; selected: boolean; href: string }) {
  const posterName = shortName(s.poster_name, s.poster_is_business);
  const dist = distanceLabel(s.distance_m);
  const full = s.status === "full" || s.seats_taken >= s.seats;
  return (
    <article className={`slot${selected ? " is-selected" : ""}`} role="listitem">
      <div className="when">
        <Board category={s.category} startsAt={s.starts_at} endsAt={s.ends_at} />
        <span className="day">
          {durationLabel(s.starts_at, s.ends_at)}
          {s.is_remote ? " · remote" : ""}
        </span>
      </div>
      <div className="body">
        <Cat category={s.category} />
        {s.boosted ? <span className="tag warn" style={{ marginLeft: 8 }}>Featured</span> : null}
        <h4>
          <Link href={href} scroll={false} aria-current={selected ? "true" : undefined}>
            {s.title}
          </Link>
        </h4>
        <div className="meta">
          {s.is_remote ? (
            <span>
              <Icon name="globe" />
              From home
            </span>
          ) : (
            <span>
              <Icon name="pin" />
              {[dist, s.area_text].filter(Boolean).join(" · ") || s.city}
            </span>
          )}
          <span className="by">
            <Avatar id={s.poster_id} name={s.poster_name} square={s.poster_is_business} size="xs" />
            {posterName} {s.poster_is_business ? <BizTag /> : s.poster_verified ? <Verified /> : null}
          </span>
          {s.policy === "women_only" ? <span className="tag ok">Women only</span> : null}
          {full ? <span className="tag muted">Full · waitlist</span> : null}
        </div>
      </div>
      <div className="actions">
        <span className="pay">
          {inr(s.pay_per_person)} <small>/ slot</small>
        </span>
        <BookButton
          slot={toSummary({ ...s, posterName })}
          mode={s.booking_mode}
          label={full && s.booking_mode === "instant" ? "Join waitlist" : undefined}
        />
      </div>
    </article>
  );
}
