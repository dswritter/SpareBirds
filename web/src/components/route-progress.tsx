"use client";

import { useEffect, useRef, useState } from "react";
import { usePathname, useSearchParams } from "next/navigation";

/**
 * Thin progress bar under the top bar. Starts the moment an in-app link is clicked and finishes when the
 * new route has rendered, so a slow page never looks like a dead click.
 */
export function RouteProgress() {
  const pathname = usePathname();
  const search = useSearchParams().toString();
  const [active, setActive] = useState(false);
  const failsafe = useRef<number | undefined>(undefined);
  const here = `${pathname}?${search}`;

  // Finish when the location actually changes.
  useEffect(() => {
    window.clearTimeout(failsafe.current);
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setActive(false);
  }, [here]);

  useEffect(() => {
    const onClick = (e: MouseEvent) => {
      if (e.defaultPrevented || e.button !== 0 || e.metaKey || e.ctrlKey || e.shiftKey || e.altKey) return;
      const a = (e.target as Element | null)?.closest?.("a");
      if (!a || (a.target && a.target !== "_self") || a.hasAttribute("download")) return;
      const url = new URL(a.href, window.location.href);
      if (url.origin !== window.location.origin) return;
      if (url.pathname === window.location.pathname && url.search === window.location.search) return;
      setActive(true);
      window.clearTimeout(failsafe.current);
      failsafe.current = window.setTimeout(() => setActive(false), 12000);
    };
    document.addEventListener("click", onClick, true);
    return () => document.removeEventListener("click", onClick, true);
  }, []);

  return <div className="routebar" data-active={active} role="progressbar" aria-hidden={!active} aria-label="Loading page" />;
}
