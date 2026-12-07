// Shown immediately while a page's data loads, so tapping a tab always responds.
export default function Loading() {
  return (
    <div className="narrow" role="status" aria-live="polite" aria-label="Loading">
      <div className="skel skel-title" />
      <div className="panel skel-panel">
        <div className="skel skel-line" style={{ width: "70%" }} />
        <div className="skel skel-line" style={{ width: "92%" }} />
        <div className="skel skel-line" style={{ width: "55%" }} />
      </div>
      <div className="panel skel-panel">
        <div className="skel skel-line" style={{ width: "60%" }} />
        <div className="skel skel-line" style={{ width: "84%" }} />
      </div>
    </div>
  );
}
