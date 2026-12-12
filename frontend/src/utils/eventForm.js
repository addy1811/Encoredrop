const MAX_SEATS = 1000;
const MAX_SOLD_PERCENT = 90;
const HOUR_MS = 60 * 60 * 1000;
const DAY_MS = 24 * HOUR_MS;

// <input type="datetime-local"> wants local time as YYYY-MM-DDTHH:mm
const toLocalInput = (date) => {
  const pad = (n) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
};

/** Sensible starting values: on sale in an hour, event in a week, 500 tickets, a quarter already sold. */
export const emptyEventForm = () => ({
  name: "",
  venue: "",
  eventTime: toLocalInput(new Date(Date.now() + 7 * DAY_MS)),
  dropTime: toLocalInput(new Date(Date.now() + HOUR_MS)),
  seatCount: 500,
  price: "",
  soldPercent: 25,
});

/** Validates the form. Returns { payload } for the API, or { error } with a message to show. */
export const buildEventPayload = (form) => {
  const name = form.name.trim();
  const venue = form.venue.trim();
  const eventTime = new Date(form.eventTime);
  const dropTime = new Date(form.dropTime);
  const seatCount = Number(form.seatCount);
  const price = Number(form.price);
  const soldPercent = Number(form.soldPercent);

  if (!name || !venue) return { error: "Enter the event name and the venue." };
  if (Number.isNaN(eventTime.getTime()) || Number.isNaN(dropTime.getTime())) {
    return { error: "Choose the event time and the time tickets go on sale." };
  }
  if (eventTime <= new Date()) return { error: "The event must be in the future." };
  if (dropTime > eventTime) return { error: "Tickets must go on sale before the event starts." };
  if (!Number.isInteger(seatCount) || seatCount < 1 || seatCount > MAX_SEATS) {
    return { error: `Number of tickets must be between 1 and ${MAX_SEATS}.` };
  }
  if (!(price > 0)) return { error: "Enter a ticket price above zero." };
  if (!Number.isInteger(soldPercent) || soldPercent < 0 || soldPercent > MAX_SOLD_PERCENT) {
    return { error: `Already-sold percentage must be between 0 and ${MAX_SOLD_PERCENT}.` };
  }

  return {
    payload: {
      name,
      venue,
      eventTime: eventTime.toISOString(),
      dropTime: dropTime.toISOString(),
      seatCount,
      priceCents: Math.round(price * 100),
      soldPercent,
    },
  };
};