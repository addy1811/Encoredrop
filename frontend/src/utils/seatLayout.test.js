import { describe, expect, it } from "vitest";
import { buildSeatLayout } from "./seatLayout";

describe("buildSeatLayout", () => {
  const seats = buildSeatLayout();

  it("makes roughly 900 seats, like the biggest event an organizer can create", () => {
    expect(seats.length).toBeGreaterThan(800);
    expect(seats.length).toBeLessThanOrEqual(1000);
  });

  it("is the same on every visit", () => {
    expect(buildSeatLayout()).toEqual(seats);
  });

  it("numbers seats 0..n-1 with unique ids", () => {
    expect(seats.map(({ id }) => id)).toEqual(seats.map((_, index) => index));
  });

  it("starts about a third of the seats as sold, so it never looks empty or sold out", () => {
    const share = seats.filter(({ sold }) => sold).length / seats.length;
    expect(share).toBeGreaterThan(0.25);
    expect(share).toBeLessThan(0.4);
  });

  it("raises each row above the one in front of it", () => {
    const heights = [...new Set(seats.map(({ row, y }) => `${row}:${y.toFixed(2)}`))].map((entry) => Number(entry.split(":")[1]));
    expect(heights).toEqual([...heights].sort((a, b) => a - b));
  });

  it("wraps around the far side of the stage, with the outer ends curling only slightly past it", () => {
    const behind = seats.filter(({ z }) => z < 0).length / seats.length;
    expect(behind).toBeGreaterThan(0.9);
    expect(seats.every(({ z }) => z < 2)).toBe(true); // never close to the camera
  });

  it("keeps every seat at least the first row's distance from the stage", () => {
    expect(seats.every(({ x, z }) => Math.hypot(x, z) >= 5.4)).toBe(true);
  });
});