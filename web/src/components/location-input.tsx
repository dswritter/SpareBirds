"use client";

import { useState } from "react";
import { Icon } from "@/components/icons";

export type PlaceValue = {
  lat: number | null;
  lng: number | null;
  /** Street-level address: only shown to the poster and confirmed people. */
  addressText: string;
  /** Public locality shown on cards, e.g. "Koramangala". */
  areaText: string;
  city: string;
};

/**
 * Location for a slot. Today it's a "lat, lng" field plus browser geolocation.
 *
 * Seam for Places autocomplete: replace <CoordinatesField> with a component
 * that calls onChange({ lat, lng, addressText, areaText, city }) from the chosen
 * prediction. Nothing else in the post form depends on how the point is picked.
 */
export function LocationInput({ value, onChange }: { value: PlaceValue; onChange: (v: PlaceValue) => void }) {
  return (
    <>
      <div className="row2">
        <div className="field">
          <label htmlFor="loc-area">Area</label>
          <input
            id="loc-area"
            className="input"
            placeholder="Koramangala"
            maxLength={120}
            value={value.areaText}
            onChange={(e) => onChange({ ...value, areaText: e.target.value })}
          />
        </div>
        <div className="field">
          <label htmlFor="loc-city">City</label>
          <input
            id="loc-city"
            className="input"
            placeholder="Bengaluru"
            maxLength={80}
            value={value.city}
            onChange={(e) => onChange({ ...value, city: e.target.value })}
          />
        </div>
      </div>
      <div className="field">
        <label htmlFor="loc-addr">Exact address</label>
        <input
          id="loc-addr"
          className="input"
          placeholder="Building, street, landmark"
          maxLength={200}
          value={value.addressText}
          onChange={(e) => onChange({ ...value, addressText: e.target.value })}
        />
        <span className="hint">Only people you confirm can see the exact address.</span>
      </div>
      <CoordinatesField value={value} onChange={onChange} />
    </>
  );
}

function CoordinatesField({ value, onChange }: { value: PlaceValue; onChange: (v: PlaceValue) => void }) {
  const [text, setText] = useState(value.lat != null && value.lng != null ? `${value.lat}, ${value.lng}` : "");
  const [msg, setMsg] = useState<string | null>(null);
  const [locating, setLocating] = useState(false);

  const parse = (t: string) => {
    setText(t);
    const m = t.match(/^\s*(-?\d+(?:\.\d+)?)\s*[, ]\s*(-?\d+(?:\.\d+)?)\s*$/);
    if (!m) {
      onChange({ ...value, lat: null, lng: null });
      setMsg(t.trim() ? "Use the format 12.9352, 77.6245" : null);
      return;
    }
    const lat = Number(m[1]);
    const lng = Number(m[2]);
    if (Math.abs(lat) > 90 || Math.abs(lng) > 180) {
      onChange({ ...value, lat: null, lng: null });
      setMsg("That isn't a valid latitude and longitude.");
      return;
    }
    setMsg(null);
    onChange({ ...value, lat, lng });
  };

  const locate = () => {
    if (!navigator.geolocation) return setMsg("Your browser can't share its location.");
    setLocating(true);
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        setLocating(false);
        const lat = Number(pos.coords.latitude.toFixed(5));
        const lng = Number(pos.coords.longitude.toFixed(5));
        setText(`${lat}, ${lng}`);
        setMsg(null);
        onChange({ ...value, lat, lng });
      },
      () => {
        setLocating(false);
        setMsg("We couldn't get your location. Type the coordinates instead.");
      },
      { enableHighAccuracy: true, timeout: 10000 },
    );
  };

  return (
    <div className="field">
      <label htmlFor="loc-ll">Map pin (latitude, longitude)</label>
      <div style={{ display: "flex", gap: 8 }}>
        <input
          id="loc-ll"
          className="input"
          inputMode="decimal"
          placeholder="12.9352, 77.6245"
          value={text}
          onChange={(e) => parse(e.target.value)}
          aria-invalid={Boolean(msg)}
        />
        <button type="button" className="btn btn-ghost" onClick={locate} disabled={locating} style={{ flex: "none" }}>
          <Icon name="locate" />
          {locating ? "Locating…" : "Use my location"}
        </button>
      </div>
      {msg ? <span className="err">{msg}</span> : <span className="hint">Used for distance in Explore. Never shown as a pin to guests.</span>}
    </div>
  );
}
