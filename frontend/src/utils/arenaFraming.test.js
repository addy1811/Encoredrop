import { describe, expect, it } from "vitest";
import { arenaFraming, journeyShift, WIDE_SCREEN } from "./arenaFraming";

const distance = ({ position, target }) => Math.hypot(...position.map((value, i) => value - target[i]));

describe("arenaFraming", () => {
  it("slides the picture right on wide screens, so the headline never covers the stage", () => {
    const wide = arenaFraming(16 / 9);
    expect(wide.shiftX).toBeGreaterThan(0);
    expect(wide.shiftX).toBeLessThan(0.3);
  });

  it("backs the camera away on tall screens until the wide arena fits", () => {
    const wide = arenaFraming(16 / 9);
    const phone = arenaFraming(0.9);
    expect(distance(phone)).toBeGreaterThan(distance(wide));
    expect(distance(phone)).toBeLessThanOrEqual(distance(wide) * 2.4 + 1e-9);
    expect(phone.shiftX).toBe(0);
  });

  it("gives real numbers for any screen shape", () => {
    [0.3, 0.5, 0.9, WIDE_SCREEN - 0.01, WIDE_SCREEN, 1.78, 3, 5].forEach((aspect) => {
      const { position, target, shiftX } = arenaFraming(aspect);
      [...position, ...target, shiftX].forEach((value) => expect(Number.isFinite(value)).toBe(true));
    });
  });

  it("moves the scroll story sideways on wide screens and upward on tall ones", () => {
    expect(journeyShift(16 / 9)).toEqual({ shiftX: 0.12, shiftY: 0 });
    expect(journeyShift(0.5)).toEqual({ shiftX: 0, shiftY: 0.14 });
  });
});