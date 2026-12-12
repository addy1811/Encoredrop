// The arena on the home page: a fan of seat rows wrapped around a stage at the origin.
// The rows wrap around the far (-z) side of the stage, the outer ends curling slightly past it,
// and rise row by row so a camera in front of the stage sees every seat.
const ROWS = 14;
const FIRST_RADIUS = 5.5;
const ROW_GAP = 1;
const SPAN = (190 * Math.PI) / 180;
const SEAT_SPACING = 0.62;
const RISE_PER_ROW = 0.32;
const SOLD_SHARE = 0.32;

// A tiny seeded random generator, so the arena looks the same on every visit
export const mulberry32 = (seed) => () => {
  seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};

/** About 900 seats, matching the biggest event an organizer can create (1000 seats). */
export const buildSeatLayout = () => {
  const random = mulberry32(2026);
  const seats = [];
  for (let row = 0; row < ROWS; row += 1) {
    const radius = FIRST_RADIUS + row * ROW_GAP;
    const count = Math.floor((radius * SPAN) / SEAT_SPACING);
    for (let i = 0; i < count; i += 1) {
      const angle = -SPAN / 2 + ((i + 0.5) / count) * SPAN;
      seats.push({
        id: seats.length,
        row,
        angle,
        x: radius * Math.sin(angle),
        y: row * RISE_PER_ROW,
        z: -radius * Math.cos(angle),
        sold: random() < SOLD_SHARE,
      });
    }
  }
  return seats;
};