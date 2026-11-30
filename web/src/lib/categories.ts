import type { Enums } from "@/lib/database.types";

export type Category = Enums<"slot_category">;
export const CATEGORIES: Category[] = ["events", "promo", "tuition", "remote"];

// Labels mirror design/tokens.json → category.*.label
export const CATEGORY_LABEL: Record<Category, string> = {
  events: "Events",
  promo: "Promo & errands",
  tuition: "Tuition",
  remote: "Remote skills",
};
export const CATEGORY_SHORT: Record<Category, string> = {
  events: "Events",
  promo: "Promo",
  tuition: "Tuition",
  remote: "Remote",
};

export const POLICY_LABEL: Record<Enums<"booking_policy">, string> = {
  anyone_verified: "Anyone verified",
  women_only: "Women only",
  saved_only: "Saved workers only",
};

export type PostKind = Enums<"post_kind">;
export const POST_KINDS: PostKind[] = ["story", "tip", "shoutout", "question"];
export const POST_KIND_LABEL: Record<PostKind, string> = {
  story: "Story",
  tip: "Tip",
  shoutout: "Shout-out",
  question: "Question",
};
export const POST_KIND_PLURAL: Record<PostKind, string> = {
  story: "Stories",
  tip: "Tips",
  shoutout: "Shout-outs",
  question: "Questions",
};
// CSS class suffix used by the mockup (k-story, k-tip, k-shout, k-ask)
export const POST_KIND_CLASS: Record<PostKind, string> = {
  story: "k-story",
  tip: "k-tip",
  shoutout: "k-shout",
  question: "k-ask",
};

/** Avatar colour from an id, so a person keeps the same colour everywhere. */
const AVATAR_COLOURS = ["var(--red)", "var(--green)", "var(--blue)", "var(--mustard)", "var(--board-2)"];
export function avatarColour(id: string) {
  let h = 0;
  for (let i = 0; i < id.length; i++) h = (h * 31 + id.charCodeAt(i)) >>> 0;
  return AVATAR_COLOURS[h % AVATAR_COLOURS.length];
}
