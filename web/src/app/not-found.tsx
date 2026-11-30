import Link from "next/link";

export default function NotFound() {
  return (
    <div className="narrow">
      <div className="panel empty">
        <span className="board lg c-events">404</span>
        <h3>We couldn&apos;t find that page</h3>
        <p>The slot or profile may have been removed.</p>
        <div className="foot-actions" style={{ justifyContent: "center" }}>
          <Link href="/" className="btn btn-primary">
            Back to Explore
          </Link>
        </div>
      </div>
    </div>
  );
}
