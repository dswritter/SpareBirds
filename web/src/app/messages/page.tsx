import type { Metadata } from "next";
import Link from "next/link";
import { Icon } from "@/components/icons";

export const metadata: Metadata = { title: "Messages" };

// The backend contract has no messaging tables yet; updates go out on WhatsApp.
export default function MessagesPage() {
  return (
    <div className="narrow">
      <div className="panel empty">
        <span className="board lg c-remote">COMING SOON</span>
        <h3>Messages are on their way</h3>
        <p>
          For now, confirmations, reminders and changes reach you on WhatsApp. Once you&apos;re confirmed for a slot, the exact address and
          reporting note show in My slots.
        </p>
        <div className="foot-actions" style={{ justifyContent: "center" }}>
          <Link href="/my-slots" className="btn btn-primary">
            <Icon name="cal" />
            Go to My slots
          </Link>
        </div>
      </div>
    </div>
  );
}
