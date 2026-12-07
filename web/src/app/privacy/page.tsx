import type { Metadata } from "next";
import Link from "next/link";

export const metadata: Metadata = {
  title: "Privacy Policy",
  description: "What SpareBirds collects, why, who sees it, and how to have it removed.",
};

export default function PrivacyPage() {
  return (
    <div className="narrow legal">
      <h1>Privacy Policy</h1>
      <p className="muted">Last updated 7 December 2026</p>
      <p>
        SpareBirds (&ldquo;we&rdquo;) runs a marketplace for weekend and time-slot work at{" "}
        <Link href="/">sparebirds.com</Link> and in our Android and iOS apps. This page explains what we collect and why.
        Questions or requests: <a href="mailto:chirp@sparebirds.com">chirp@sparebirds.com</a>.
      </p>

      <h2>What we collect</h2>
      <ul>
        <li>
          <b>Account details.</b> Your mobile number (used to sign in), your name, and your email if you add one. If you
          choose Google sign-in we receive your Google name, email address and profile picture. We never see your Google
          password.
        </li>
        <li>
          <b>Your profile.</b> What you choose to add: photo, bio, skills, the area you live in, and your availability and
          preferences.
        </li>
        <li>
          <b>Slots and activity.</b> Slots you post or apply for, messages, reviews, attendance and the pay figures recorded
          for completed slots.
        </li>
        <li>
          <b>Private details.</b> Gender, an emergency contact, and your approximate home location, if you provide them.
          These are not shown to other users. Gender is only checked by our servers to apply a slot&rsquo;s &ldquo;women
          only&rdquo; setting.
        </li>
        <li>
          <b>Verification.</b> If you upload an ID document to get verified, it is stored privately and is not visible to
          other users.
        </li>
        <li>
          <b>Location.</b> Only if you allow it in your device or browser, to show slots near you. You can pick a city
          instead.
        </li>
        <li>
          <b>Technical data.</b> Basic logs such as time of request, device and browser type, used to keep the service
          running and secure.
        </li>
      </ul>

      <h2>How we use it</h2>
      <ul>
        <li>To create your account and let you post, apply for and manage slots.</li>
        <li>To send one-time codes and booking updates by SMS and email.</li>
        <li>To show people the right slots and to keep the service safe, for example to prevent misuse.</li>
      </ul>
      <p>We do not sell your personal data and we do not show advertising.</p>

      <h2>Who can see what</h2>
      <ul>
        <li>Your public profile (name, photo, bio, skills, ratings and completed slots) is visible to other users.</li>
        <li>
          A slot&rsquo;s exact address is shown only to the person who posted it and to people confirmed for it.
        </li>
        <li>Your private details listed above are not shown to other users.</li>
      </ul>

      <h2>Services we use</h2>
      <p>We rely on these providers to run SpareBirds, and they process data on our behalf:</p>
      <ul>
        <li>Supabase: database, sign-in and file storage.</li>
        <li>Vercel: hosting for the website.</li>
        <li>2Factor.in: sending one-time passwords by SMS.</li>
        <li>Resend: sending email.</li>
        <li>Google: optional sign-in with Google.</li>
      </ul>

      <h2>Where it is stored and for how long</h2>
      <p>
        Data is stored on our providers&rsquo; servers in Asia-Pacific data centres. We keep your data while your account
        exists. When you ask us to delete your account we remove your profile and the content tied to it, except records we
        must keep for safety or legal reasons.
      </p>

      <h2>Your choices</h2>
      <ul>
        <li>Edit or remove profile details from your profile at any time.</li>
        <li>Turn off location access in your device or browser settings.</li>
        <li>
          Ask us to give you a copy of your data or delete your account by emailing{" "}
          <a href="mailto:chirp@sparebirds.com">chirp@sparebirds.com</a> from the email on your account, or from the phone
          number you signed in with.
        </li>
      </ul>

      <h2>Age</h2>
      <p>SpareBirds is for people aged 18 and over.</p>

      <h2>Changes</h2>
      <p>If we change this policy in a way that matters, we will update the date above and tell you in the app.</p>

      <p>
        See also our <Link href="/terms">Terms of Service</Link>.
      </p>
    </div>
  );
}
