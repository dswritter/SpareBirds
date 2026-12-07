import type { Metadata } from "next";
import Link from "next/link";

export const metadata: Metadata = {
  title: "Terms of Service",
  description: "The rules for using SpareBirds to find or post weekend and time-slot work.",
};

export default function TermsPage() {
  return (
    <div className="narrow legal">
      <h1>Terms of Service</h1>
      <p className="muted">Last updated 7 December 2026</p>
      <p>
        These terms apply when you use SpareBirds at <Link href="/">sparebirds.com</Link> or in our Android and iOS apps.
        By creating an account or using the service you agree to them. Questions:{" "}
        <a href="mailto:chirp@sparebirds.com">chirp@sparebirds.com</a>.
      </p>

      <h2>What SpareBirds is</h2>
      <p>
        SpareBirds is a marketplace where people post short, time-bound jobs (&ldquo;slots&rdquo;) and other people apply
        for them. We connect the two sides. We are not the employer or the agent of anyone who posts or takes a slot, and
        we do not guarantee that a slot will go ahead or that anyone will turn up.
      </p>

      <h2>Your account</h2>
      <ul>
        <li>You must be 18 or over and give us accurate details.</li>
        <li>Keep your sign-in secure. You are responsible for what happens under your account.</li>
        <li>Business accounts are for posting slots only and cannot apply for them.</li>
      </ul>

      <h2>Posting and taking slots</h2>
      <ul>
        <li>Posters must describe a slot honestly, including the time, place, pay and what the work involves.</li>
        <li>Applicants must only apply if they intend to attend. Cancelling shortly before a slot starts counts against your show-up record.</li>
        <li>
          Pay is agreed and settled directly between the poster and the person doing the slot. SpareBirds does not hold
          or process payments at this time.
        </li>
        <li>Work must be lawful. You are responsible for any permissions, taxes or obligations that apply to you.</li>
      </ul>

      <h2>Behaviour</h2>
      <p>Do not harass anyone, post false or illegal content, misuse other people&rsquo;s details, or try to break or overload the service. We may remove content or suspend accounts that break these rules.</p>

      <h2>Your content</h2>
      <p>
        You own what you post. You allow us to display it to other users and to store and process it to run the service.
      </p>

      <h2>Liability</h2>
      <p>
        The service is provided as it is. To the extent the law allows, we are not liable for losses arising from slots,
        for what other users do, or for the service being unavailable. Nothing here limits rights you have under Indian
        law that cannot be limited.
      </p>

      <h2>Ending your account</h2>
      <p>
        You can stop using SpareBirds at any time and ask us to delete your account, as described in our{" "}
        <Link href="/privacy">Privacy Policy</Link>. We may suspend or close accounts that break these terms.
      </p>

      <h2>Changes and governing law</h2>
      <p>
        We may update these terms and will change the date above when we do. These terms are governed by the laws of
        India.
      </p>
    </div>
  );
}
