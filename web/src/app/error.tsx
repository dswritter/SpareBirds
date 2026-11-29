"use client";

export default function ErrorPage({ reset }: { error: Error & { digest?: string }; reset: () => void }) {
  return (
    <div className="narrow">
      <div className="panel empty" role="alert">
        <span className="board lg c-promo">OOPS</span>
        <h3>Something went wrong</h3>
        <p>Please try again. If it keeps happening, check your connection.</p>
        <div className="foot-actions" style={{ justifyContent: "center" }}>
          <button className="btn btn-primary" onClick={reset}>
            Try again
          </button>
        </div>
      </div>
    </div>
  );
}
