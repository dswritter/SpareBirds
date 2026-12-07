/** Where the visitor last was, kept in a plain cookie so server pages can use it (no personal account data). */
export const LOC_COOKIE = "sb_loc";

export type SavedLocation = { lat: number; lng: number; area: string; city: string };

export function parseSavedLocation(raw: string | undefined | null): SavedLocation | null {
  if (!raw) return null;
  try {
    const [lat, lng, area = "", city = ""] = decodeURIComponent(raw).split("|");
    const la = Number(lat);
    const ln = Number(lng);
    if (!Number.isFinite(la) || !Number.isFinite(ln) || Math.abs(la) > 90 || Math.abs(ln) > 180) return null;
    return { lat: la, lng: ln, area: area.slice(0, 120), city: city.slice(0, 80) };
  } catch {
    return null;
  }
}

export function serializeSavedLocation(l: SavedLocation) {
  return encodeURIComponent([l.lat.toFixed(5), l.lng.toFixed(5), l.area.replace(/\|/g, " "), l.city.replace(/\|/g, " ")].join("|"));
}
