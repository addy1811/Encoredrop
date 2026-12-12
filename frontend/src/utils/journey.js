// The scroll story on the home page, as plain functions of scroll progress p (0 to 1).
// Four stations along the x axis; the camera flies from one to the next as the reader scrolls.
//   1 queue (people file through a gate)   2 seat map   3 hold timer   4 ticket
import { mulberry32 } from "./seatLayout";
import { clamp01, smoothstep } from "./scrollMath";

export const STEP_COUNT = 4;
export const STATION_X = [0, 30, 60, 90];

// ---- camera rail ----
const KEYFRAMES = [
  { position: [5, 7, 9], target: [0, 0, -9] },
  { position: [30, 15, 10], target: [30, 0, -0.5] },
  { position: [60, 3.4, 8], target: [60, 0.9, 0] },
  { position: [90, 1.4, 8], target: [90, 0.95, 0] },
];
const BLEND = 0.08; // half-width of each fly-over between stations, in scroll progress
const FLY_LIFT = 2.2; // how high the camera arcs while flying between stations

const lerp3 = (a, b, t) => a.map((value, i) => value + (b[i] - value) * t);

export const cameraPose = (p) => {
  let { position, target } = KEYFRAMES[0];
  let lift = 0;
  for (let s = 0; s < STEP_COUNT - 1; s += 1) {
    const edge = (s + 1) / STEP_COUNT;
    const t = smoothstep(edge - BLEND, edge + BLEND, p);
    position = lerp3(position, KEYFRAMES[s + 1].position, t);
    target = lerp3(target, KEYFRAMES[s + 1].target, t);
    lift += Math.sin(Math.PI * t) * FLY_LIFT;
  }
  // a gentle sway tied to scrolling, so the picture is never perfectly still while you scroll
  return {
    position: [position[0] + Math.sin(p * 18) * 0.12, position[1] + lift + Math.cos(p * 14) * 0.06, position[2]],
    target,
  };
};

/** Each station's own 0..1 clock. It finishes just before the camera leaves for the next station. */
export const stationProgress = (index, p) => clamp01((p - (index / STEP_COUNT + 0.02)) / 0.14);

// ---- station 1: the queue ----
export const QUEUE_LENGTH = 44;
const QUEUE_SPACING = 0.95;
const QUEUE_ADVANCE = 9; // how far the line shuffles forward over the whole station
export const GATE = { y: 1, z: 1, radius: 1.3 };

/** Where queue member i is when the line has moved `local` of the way. Members snake in, straighten at the gate. */
export const queueMember = (i, local) => {
  const z = -1.6 - i * QUEUE_SPACING + local * QUEUE_ADVANCE;
  return {
    x: Math.sin(z * 0.3) * 3.2 * (1 - smoothstep(-7, 0, z)),
    y: 0.4,
    z,
    scale: 1 - smoothstep(1.5, 3.5, z), // shrinks away once inside
    admitted: z > GATE.z - 0.8, // turns mint as it reaches the gate
  };
};

// ---- station 2: the seat map ----
export const GRID = { cols: 12, rows: 7, spacing: 1.2 };
export const MY_SEAT = { col: 7, row: 3 };
const soldRandom = mulberry32(7);
const SOLD_GRID = Array.from({ length: GRID.cols * GRID.rows }, () => soldRandom() < 0.3);

export const gridSeat = (col, row, local) => {
  const index = row * GRID.cols + col;
  const centerCol = (GRID.cols - 1) / 2;
  const centerRow = (GRID.rows - 1) / 2;
  const fromCenter = Math.hypot(col - centerCol, row - centerRow) / Math.hypot(centerCol, centerRow);
  const mine = col === MY_SEAT.col && row === MY_SEAT.row;
  const selected = mine ? smoothstep(0.62, 0.9, local) : 0;
  let state = SOLD_GRID[index] ? "sold" : "available";
  if (mine) state = selected > 0.3 ? "mine" : "available";
  return {
    x: (col - centerCol) * GRID.spacing,
    y: selected * 0.7,
    z: (row - centerRow) * GRID.spacing,
    scale: smoothstep(fromCenter * 0.5, fromCenter * 0.5 + 0.18, local) * (1 + selected * 0.35), // the map builds outward from the middle
    state,
  };
};

// ---- station 3: the hold timer ----
export const RING_DOTS = 60;
export const RING_RADIUS = 2.6;
export const RING_CENTER_Y = 0.95;

/** A dot of the countdown ring: lit (amber) once the timer has passed it, clockwise from the top. */
export const ringDot = (k, local) => {
  const angle = (k / RING_DOTS) * Math.PI * 2;
  const lit = k / RING_DOTS < local;
  return { x: RING_RADIUS * Math.sin(angle), y: RING_CENTER_Y + RING_RADIUS * Math.cos(angle), z: 0, lit, scale: lit ? 1.3 : 1 };
};

export const heldSeat = (local) => ({ y: RING_CENTER_Y + Math.sin(local * 14) * 0.1, scale: 2.2 });

// ---- station 4: the ticket ----
const easeInOut = (t) => t * t * (3 - 2 * t);

export const ticketPose = (local) => ({
  rotationY: easeInOut(local) * Math.PI * 2, // one full turn
  paid: smoothstep(0.2, 0.6, local), // amber becomes mint
  pulse: local > 0.65 ? (local - 0.65) / 0.35 : 0, // a ring spreads out once it is paid
});

// ---- floating background blocks that give each station depth as the camera moves ----
export const decorBlocks = (station) => {
  const random = mulberry32(100 + station);
  return Array.from({ length: 22 }, () => ({
    x: STATION_X[station] + (random() - 0.5) * 34, // wide enough that neighbouring stations overlap, so the fly-over is never empty
    y: -0.5 + random() * 4.5,
    z: -14 + random() * 12,
    size: 0.3 + random() * 0.5,
  }));
};

// ---- the track: a dotted path along the ground that joins the stations, so flying between them shows motion ----
export const TRACK_DOTS = 100;
export const trackDot = (k) => ({ x: -6 + k * 1.05, y: 0.02, z: 3.2 });