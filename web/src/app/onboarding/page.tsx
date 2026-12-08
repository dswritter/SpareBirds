import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { getViewer } from "@/lib/session";
import { safeNext } from "@/lib/safe-next";
import { NotConfigured } from "@/components/ui";
import { CATEGORIES } from "@/lib/categories";
import { PreferencesForm } from "./preferences-form";

export const metadata: Metadata = { title: "Your preferences" };

export default async function OnboardingPage({ searchParams }: PageProps<"/onboarding">) {
  const sp = await searchParams;
  const next = safeNext(Array.isArray(sp.next) ? sp.next[0] : sp.next);
  const editing = sp.edit === "1";
  const viewer = await getViewer();
  if (!viewer.configured) {
    return (
      <div className="narrow">
        <NotConfigured what="Saving preferences" />
      </div>
    );
  }
  if (!viewer.user) redirect(`/signin?next=${encodeURIComponent("/onboarding")}`);
  const { data } = await viewer.supabase
    .from("preferences")
    .select("scope, radius_km, categories, availability, min_pay, women_safe_first, include_remote, city")
    .maybeSingle();
  return (
    <div className="narrow">
      <PreferencesForm
        next={editing ? "/profile" : next}
        editing={editing}
        isBusiness={Boolean(viewer.profile?.is_business)}
        area={viewer.profile?.home_area ?? null}
        profileCity={viewer.profile?.city ?? null}
        initial={{
          scope: data?.scope ?? "nearby",
          radiusKm: data?.radius_km ?? 5,
          categories: data?.categories ?? CATEGORIES,
          availability: data?.availability ?? "000000000000000111111",
          minPay: data?.min_pay ?? 0,
          womenSafeFirst: data?.women_safe_first ?? false,
          includeRemote: data?.include_remote ?? true,
          city: data?.city ?? null,
        }}
      />
    </div>
  );
}
