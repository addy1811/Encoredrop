const BOOT_DELAY = 0.4; // seconds before the ripple leaves the stage
const BOOT_SPEED = 9; // how fast the ripple travels outward, in world units per second
const CURSOR_RADIUS = 0.18; // how close (in screen units) the pointer must be to warm a seat
const FLASH_SECONDS = 1.1; // how long a seat glows while it is being bought
const MIN_SALE_GAP = 0.8;
const MAX_SALE_GAP = 2;
const PICK_ATTEMPTS = 30;

export const createArena = (seats, { reducedMotion = false } = {}) => ({
  seats,
  reducedMotion,
  sold: Uint8Array.from(seats, (seat) => (seat.sold ? 1 : 0)),
  heat: new Float32Array(seats.length), // glow from the cursor, 0 to 1
  flash: new Float32Array(seats.length), // glow while being bought, 1 down to 0
  buying: new Uint8Array(seats.length),
  distanceFromStage: Float32Array.from(seats, ({ x, z }) => Math.hypot(x, z)),
  nextSale: 1.5,
});

/** Seats light up from the stage outward. With reduced motion everything is on from the start. */
export const isSeatOn = (arena, index, t) =>
  arena.reducedMotion || arena.distanceFromStage[index] < (t - BOOT_DELAY) * BOOT_SPEED;

const pickSeat = (arena, random, accept) => {
  for (let attempt = 0; attempt < PICK_ATTEMPTS; attempt += 1) {
    const index = Math.floor(random() * arena.seats.length);
    if (accept(index)) return index;
  }
  return -1;
};

const startSale = (arena, t, random) => {
  const buyer = pickSeat(arena, random, (i) => !arena.sold[i] && !arena.buying[i] && isSeatOn(arena, i, t));
  if (buyer >= 0) {
    arena.buying[buyer] = 1;
    arena.flash[buyer] = 1;
  }
  // every sale puts one older sold seat back on sale, so the arena never sells out for good
  const restocked = pickSeat(arena, random, (i) => arena.sold[i]);
  if (restocked >= 0) arena.sold[restocked] = 0;
  arena.nextSale = t + MIN_SALE_GAP + random() * (MAX_SALE_GAP - MIN_SALE_GAP);
};

/**
 * Advances the arena by one frame.
 * cursorDistance(i) is how far seat i is from the pointer on screen; the renderer supplies it.
 */
export const stepArena = (arena, { t, delta, cursorDistance, random = Math.random }) => {
  const ease = Math.min(1, delta * 10);

  for (let i = 0; i < arena.seats.length; i += 1) {
    const distance = cursorDistance(i);
    const target = distance < CURSOR_RADIUS ? 1 - distance / CURSOR_RADIUS : 0;
    arena.heat[i] += (target - arena.heat[i]) * ease;

    if (arena.buying[i]) {
      arena.flash[i] = Math.max(0, arena.flash[i] - delta / FLASH_SECONDS);
      if (arena.flash[i] === 0) {
        arena.sold[i] = 1;
        arena.buying[i] = 0;
      }
    }
  }

  if (!arena.reducedMotion && t >= arena.nextSale) startSale(arena, t, random);
};

/** What to draw for one seat: its colour state and how much it glows (0 to 1). */
export const seatLook = (arena, index, t) => {
  if (!isSeatOn(arena, index, t)) return { state: "off", glow: 0 };
  const glow = Math.max(arena.heat[index], arena.buying[index] ? arena.flash[index] : 0);
  return { state: arena.sold[index] ? "sold" : "available", glow };
};