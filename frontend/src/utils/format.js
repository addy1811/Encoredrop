const CURRENCY = import.meta.env.VITE_CURRENCY || "INR";

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
export const isUuid = (value) => UUID.test(value ?? "");

export const formatMoney = (cents) =>
  new Intl.NumberFormat(undefined, { style: "currency", currency: CURRENCY }).format(cents / 100);

/** Accepts an ISO string (any fraction length) or epoch seconds; returns epoch millis. */
export const toMillis = (value) => {
  if (value == null) return null;
  if (typeof value === "number") return value < 1e12 ? value * 1000 : value;
  return new Date(String(value).replace(/(\.\d{3})\d+/, "$1")).getTime();
};

export const formatDateTime = (value) => (value ? new Date(toMillis(value)).toLocaleString() : "");

export const formatClock = (secs) => `${Math.floor(secs / 60)}:${String(secs % 60).padStart(2, "0")}`;

export const errorMessage = (err) => {
  if (err?.response?.data?.message) return err.response.data.message;
  if (err?.response) return `Request failed (${err.response.status})`;
  return "Cannot reach the server. Is the backend running?";
};

export const uuid = () =>
  globalThis.crypto?.randomUUID
    ? globalThis.crypto.randomUUID()
    : "xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx".replace(/[xy]/g, (c) => {
        const r = (Math.random() * 16) | 0;
        return (c === "x" ? r : (r & 0x3) | 0x8).toString(16);
      });

/** "Priya Nair" -> "PN", "Adi" -> "A", empty -> "?". Used for the profile picture. */
export const initials = (name) => {
  const words = String(name ?? "").trim().split(/\s+/).filter(Boolean);
  if (words.length === 0) return "?";
  const first = [...words[0]][0];
  const last = words.length > 1 ? [...words[words.length - 1]][0] : "";
  return (first + last).toUpperCase();
};