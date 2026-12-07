import type { Metadata } from "next";
import { cookies } from "next/headers";
import { LOC_COOKIE, parseSavedLocation } from "@/lib/saved-location";
import { getViewer } from "@/lib/session";
import { NotConfigured } from "@/components/ui";
import { SignInForm } from "@/components/sign-in-form";
import { Icon } from "@/components/icons";
import { PostForm } from "./post-form";

export const metadata: Metadata = { title: "Post a slot" };

export default async function PostPage() {
  const viewer = await getViewer();
  if (!viewer.configured) {
    return (
      <div className="post-grid">
        <PostForm defaults={{ city: "Bengaluru", area: "" }} disabled notice={<NotConfigured what="Posting a slot" />} />
      </div>
    );
  }
  if (!viewer.user) {
    return (
      <div className="narrow">
        <div className="panel">
          <span className="tag muted">
            <Icon name="lock" />
            One step before posting
          </span>
          <h1 className="m-title" style={{ marginTop: 8 }}>
            Sign in to post a slot
          </h1>
          <p className="muted" style={{ marginBottom: 16 }}>
            It takes 20 seconds. Then you&apos;ll land right back on this form.
          </p>
          <SignInForm next="/post" showName />
        </div>
      </div>
    );
  }
  const saved = parseSavedLocation((await cookies()).get(LOC_COOKIE)?.value);
  return (
    <div className="post-grid">
      <PostForm
        defaults={{ city: viewer.profile?.city || saved?.city || "Bengaluru", area: viewer.profile?.home_area || saved?.area || "" }}
        posterName={viewer.profile?.is_business ? (viewer.profile.business_name ?? viewer.profile.display_name) : viewer.profile?.display_name}
      />
    </div>
  );
}
