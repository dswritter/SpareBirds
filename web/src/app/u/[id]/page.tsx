import type { Metadata } from "next";
import { notFound, redirect } from "next/navigation";
import { getViewer } from "@/lib/session";
import { NotConfigured } from "@/components/ui";
import { ActButton } from "@/components/act-button";
import { toggleSavedWorker } from "@/app/actions";
import { loadReviews, ProfileTop, ReviewList, SkillChips, StatsRow } from "../../profile/profile-parts";

export const metadata: Metadata = { title: "Profile" };

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** Public profile: anyone (guests included) can see the card, stats and reviews. */
export default async function PublicProfilePage({ params }: PageProps<"/u/[id]">) {
  const { id } = await params;
  if (!UUID.test(id)) notFound();
  const viewer = await getViewer();
  if (!viewer.configured) {
    return (
      <div className="narrow">
        <NotConfigured what="Profiles" />
      </div>
    );
  }
  if (viewer.user?.id === id) redirect("/profile");
  const sb = viewer.supabase;
  const [{ data: p }, { data: statsRows }, reviews, savedRes] = await Promise.all([
    sb.from("profiles").select("*").eq("id", id).maybeSingle(),
    sb.rpc("profile_stats", { p_user_id: id }),
    loadReviews(sb, id),
    viewer.user ? sb.from("saved_workers").select("worker_id").eq("poster_id", viewer.user.id).eq("worker_id", id) : Promise.resolve({ data: [] }),
  ]);
  if (!p) notFound();
  const stats = statsRows?.[0] ?? null;
  const isSaved = (savedRes.data ?? []).length > 0;

  return (
    <div className="pf-grid">
      <aside className="pf-card">
        <ProfileTop p={p} userId={id} isSelf={false} />
        <div className="pf-sec">
          <StatsRow stats={stats} isBusiness={p.is_business} extra={{ paidOnTime: null, regulars: 0 }} />
        </div>
        {p.bio ? (
          <div className="pf-sec">
            <h5>About</h5>
            <p className="muted" style={{ whiteSpace: "pre-line", overflowWrap: "anywhere" }}>{p.bio}</p>
          </div>
        ) : null}
        {!p.is_business ? (
          <div className="pf-sec">
            <h5>Good at</h5>
            <SkillChips p={p} />
          </div>
        ) : null}
        {viewer.user && !p.is_business ? (
          <div className="pf-sec">
            <ActButton
              action={toggleSavedWorker.bind(null, id, !isSaved)}
              className="btn btn-ghost"
              okText={isSaved ? "Removed from your regulars." : "Saved as a regular."}
            >
              {isSaved ? "Remove from my regulars" : "Save as a regular"}
            </ActButton>
          </div>
        ) : null}
      </aside>
      <div className="pf-right">
        <div className="pf-2">
          {p.is_business ? (
            <ReviewList title="What workers say" rows={reviews.fromHired} empty="No reviews yet." />
          ) : (
            <>
              <ReviewList title="What posters say" rows={reviews.fromPosters} empty="No reviews from posters yet." />
              <ReviewList title="What people they hired say" rows={reviews.fromHired} empty="No reviews from hires yet." />
            </>
          )}
        </div>
      </div>
    </div>
  );
}
