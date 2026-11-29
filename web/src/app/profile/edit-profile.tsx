"use client";

import { useEffect, useRef, useState, useTransition } from "react";
import { useRouter } from "next/navigation";
import { updateProfile } from "@/app/actions";
import { useApp } from "@/components/app-context";
import { Icon } from "@/components/icons";

export type EditableProfile = {
  display_name: string;
  business_name: string | null;
  bio: string | null;
  home_area: string | null;
  city: string | null;
  skills: string[];
  languages: string[];
  is_business: boolean;
};

export function EditProfileButton({ profile, label = "Edit", className = "link" }: { profile: EditableProfile; label?: string; className?: string }) {
  const [open, setOpen] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [pending, start] = useTransition();
  const router = useRouter();
  const { toast } = useApp();
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    ref.current?.querySelector<HTMLElement>("input")?.focus();
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && setOpen(false);
    document.addEventListener("keydown", onKey);
    return () => document.removeEventListener("keydown", onKey);
  }, [open]);

  return (
    <>
      <button className={className} onClick={() => setOpen(true)}>
        {label}
      </button>
      {open ? (
        <div className="scrim" onClick={(e) => e.target === e.currentTarget && setOpen(false)}>
          <div className="dialog" role="dialog" aria-modal="true" aria-labelledby="edit-t" ref={ref} style={{ width: 520, textTransform: "none", letterSpacing: 0, color: "var(--ink)", fontWeight: 400 }}>
            <button className="close" aria-label="Close" onClick={() => setOpen(false)}>
              <Icon name="x" />
            </button>
            <h3 id="edit-t">{profile.is_business ? "Business details" : "Edit profile"}</h3>
            <form
              style={{ marginTop: 14 }}
              action={(fd) =>
                start(async () => {
                  setError(null);
                  const res = await updateProfile(fd);
                  if (!res.ok) return setError(res.message);
                  toast("Profile saved.");
                  setOpen(false);
                  router.refresh();
                })
              }
            >
              {profile.is_business ? (
                <div className="field">
                  <label htmlFor="e-biz">Business name</label>
                  <input id="e-biz" name="business_name" className="input" maxLength={120} defaultValue={profile.business_name ?? ""} required />
                </div>
              ) : null}
              <div className="field">
                <label htmlFor="e-name">{profile.is_business ? "Contact person" : "Your name"}</label>
                <input id="e-name" name="display_name" className="input" maxLength={80} defaultValue={profile.display_name} required />
              </div>
              <div className="row2">
                <div className="field">
                  <label htmlFor="e-area">Area</label>
                  <input id="e-area" name="home_area" className="input" maxLength={120} defaultValue={profile.home_area ?? ""} />
                </div>
                <div className="field">
                  <label htmlFor="e-city">City</label>
                  <input id="e-city" name="city" className="input" maxLength={80} defaultValue={profile.city ?? ""} />
                </div>
              </div>
              <div className="field">
                <label htmlFor="e-bio">About</label>
                <textarea id="e-bio" name="bio" className="input" maxLength={600} defaultValue={profile.bio ?? ""} />
              </div>
              {!profile.is_business ? (
                <>
                  <div className="field">
                    <label htmlFor="e-skills">Good at</label>
                    <input id="e-skills" name="skills" className="input" defaultValue={profile.skills.join(", ")} placeholder="Event staff, Promotions, App testing" />
                    <span className="hint">Separate with commas.</span>
                  </div>
                  <div className="field">
                    <label htmlFor="e-langs">Languages</label>
                    <input id="e-langs" name="languages" className="input" defaultValue={profile.languages.join(", ")} placeholder="Hindi, Kannada, English" />
                  </div>
                </>
              ) : null}
              {error ? <p className="err" role="alert" style={{ marginBottom: 10 }}>{error}</p> : null}
              <button className="btn btn-primary" style={{ width: "100%", height: 48 }} disabled={pending}>
                {pending ? "Saving…" : "Save"}
              </button>
            </form>
          </div>
        </div>
      ) : null}
    </>
  );
}
