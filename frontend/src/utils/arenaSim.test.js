import { describe, expect, it } from "vitest";
import { createArena, isSeatOn, seatLook, stepArena } from "./arenaSim";
import { buildSeatLayout } from "./seatLayout";

const seats = buildSeatLayout();
const FAR = () => 99; // pointer nowhere near any seat
const soldCount = (arena) => arena.sold.reduce((total, flag) => total + flag, 0);

// a repeatable "random": cycles through fixed values
const cycle = (...values) => {
  let i = 0;
  return () => values[i++ % values.length];
};

describe("opening ripple", () => {
  it("lights seats from the stage outward", () => {
    const arena = createArena(seats);
    const nearest = arena.distanceFromStage.indexOf(Math.min(...arena.distanceFromStage));
    const farthest = arena.distanceFromStage.indexOf(Math.max(...arena.distanceFromStage));

    expect(isSeatOn(arena, nearest, 0)).toBe(false); // nothing is on at the very start
    expect(isSeatOn(arena, nearest, 1.2)).toBe(true); // the front row comes on first
    expect(isSeatOn(arena, farthest, 1.2)).toBe(false);
    expect(isSeatOn(arena, farthest, 5)).toBe(true); // and the ripple reaches the back
  });

  it("shows off seats as dark and never glowing", () => {
    const arena = createArena(seats);
    arena.heat.fill(1);
    expect(seatLook(arena, 0, 0)).toEqual({ state: "off", glow: 0 });
  });

  it("starts fully lit with reduced motion", () => {
    const arena = createArena(seats, { reducedMotion: true });
    expect(isSeatOn(arena, 0, 0)).toBe(true);
    expect(["available", "sold"]).toContain(seatLook(arena, 0, 0).state);
  });
});

describe("cursor", () => {
  it("warms seats near the pointer and leaves the rest alone", () => {
    const arena = createArena(seats, { reducedMotion: true });
    stepArena(arena, { t: 1, delta: 0.1, cursorDistance: (i) => (i === 10 ? 0.02 : 99) });

    expect(arena.heat[10]).toBeGreaterThan(0.3);
    expect(arena.heat[11]).toBe(0);
    expect(seatLook(arena, 10, 1).glow).toBe(arena.heat[10]);
  });

  it("cools seats down again after the pointer leaves", () => {
    const arena = createArena(seats, { reducedMotion: true });
    stepArena(arena, { t: 1, delta: 0.1, cursorDistance: () => 0 });
    const warm = arena.heat[5];

    for (let frame = 0; frame < 60; frame += 1) stepArena(arena, { t: 2 + frame / 60, delta: 1 / 60, cursorDistance: FAR });

    expect(arena.heat[5]).toBeLessThan(warm / 10);
  });
});

describe("live sales", () => {
  it("sells a seat: it glows while being bought, then turns sold", () => {
    const arena = createArena(seats);
    const t0 = 10; // long after the opening ripple
    const available = arena.sold.indexOf(0);
    const random = cycle(available / seats.length + 1e-9, 0.5);

    stepArena(arena, { t: t0, delta: 1 / 60, cursorDistance: FAR, random });
    expect(arena.buying[available]).toBe(1);
    expect(seatLook(arena, available, t0).glow).toBeGreaterThan(0.9);

    for (let frame = 0; frame < 90; frame += 1) {
      stepArena(arena, { t: t0 + 0.02 + frame / 60, delta: 1 / 60, cursorDistance: FAR, random: () => 0.5 });
    }
    expect(arena.buying[available]).toBe(0);
    expect(arena.sold[available]).toBe(1);
  });

  it("does not sell during the opening ripple, or at all with reduced motion", () => {
    const early = createArena(seats);
    stepArena(early, { t: 1.6, delta: 1 / 60, cursorDistance: FAR, random: () => 0.9 });
    // the far seats are not lit yet, so the first pick (a far seat) is refused
    expect(early.buying.some(Boolean)).toBe(false);

    const still = createArena(seats, { reducedMotion: true });
    for (let frame = 0; frame < 600; frame += 1) stepArena(still, { t: frame / 60, delta: 1 / 60, cursorDistance: FAR });
    expect(still.buying.some(Boolean)).toBe(false);
    expect(soldCount(still)).toBe(seats.filter(({ sold }) => sold).length);
  });

  it("restocks as it sells, so a long visit never ends in a sold-out arena", () => {
    const arena = createArena(seats);
    const start = soldCount(arena);

    for (let frame = 0; frame < 60 * 600; frame += 1) {
      stepArena(arena, { t: 10 + frame / 60, delta: 1 / 60, cursorDistance: FAR });
    }

    const end = soldCount(arena);
    expect(end).toBeLessThan(seats.length * 0.6);
    expect(end).toBeGreaterThan(start * 0.5);
  });
});