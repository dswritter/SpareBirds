"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useApp } from "@/components/app-context";
import { Icon } from "@/components/icons";

const isActive = (pathname: string, href: string) => (href === "/" ? pathname === "/" : pathname.startsWith(href));

export function TopNav({ newApplicants, unreadMessages }: { newApplicants: boolean; unreadMessages: boolean }) {
  const pathname = usePathname();
  const links = [
    { href: "/", label: "Explore" },
    { href: "/my-slots", label: "My slots", dot: newApplicants },
    { href: "/community", label: "Community" },
    { href: "/messages", label: "Messages", dot: unreadMessages },
  ];
  return (
    <nav className="topnav" aria-label="Main">
      {links.map((l) => (
        <Link key={l.href} href={l.href} aria-current={isActive(pathname, l.href) ? "page" : undefined}>
          {l.label}
          {l.dot ? <i className="dotn" aria-label="new applicants" /> : null}
        </Link>
      ))}
    </nav>
  );
}

/** Phone tab bar: Explore · My slots · Post (centre, yellow) · Community · Profile. */
export function TabBar() {
  const pathname = usePathname();
  const { viewer, openGate } = useApp();
  const tab = (href: string, label: string, icon: Parameters<typeof Icon>[0]["name"]) => (
    <Link href={href} aria-current={isActive(pathname, href) ? "page" : undefined}>
      <Icon name={icon} />
      {label}
    </Link>
  );
  return (
    <nav className="tabbar" aria-label="Tabs">
      {tab("/", "Explore", "compass")}
      {tab("/my-slots", "My slots", "cal")}
      <Link
        href="/post"
        className="post-tab"
        aria-current={isActive(pathname, "/post") ? "page" : undefined}
        onClick={(e) => {
          if (!viewer.signedIn) {
            e.preventDefault();
            openGate({ action: "post", next: "/post" });
          }
        }}
      >
        <span className="fab">
          <Icon name="plus" />
        </span>
        Post
      </Link>
      {tab("/community", "Community", "chat")}
      {tab("/profile", "Profile", "user")}
    </nav>
  );
}
