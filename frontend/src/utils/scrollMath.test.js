import { describe, expect, it } from "vitest";
import { clamp01, sectionProgress, smoothstep, stepVisibility, viewProgress } from "./scrollMath";

describe("smoothstep", () => {
  it("is 0 before, 1 after, and rises smoothly in between", () => {
    expect(smoothstep(2, 4, 1)).toBe(0);
    expect(smoothstep(2, 4, 5)).toBe(1);
    expect(smoothstep(2, 4, 3)).toBe(0.5);
    const values = [2.2, 2.6, 3, 3.4, 3.8].map((x) => smoothstep(2, 4, x));
    expect(values).toEqual([...values].sort((a, b) => a - b));
  });
});

describe("sectionProgress", () => {
  const section = (top) => ({ top, height: 4600 });

  it("is 0 when the section reaches the top and 1 when its end reaches the bottom of the screen", () => {
    expect(sectionProgress(section(0), 1000)).toBe(0);
    expect(sectionProgress(section(-1800), 1000)).toBe(0.5);
    expect(sectionProgress(section(-3600), 1000)).toBe(1);
  });

  it("stays between 0 and 1 however far you scroll, and never divides by zero", () => {
    expect(sectionProgress(section(500), 1000)).toBe(0);
    expect(sectionProgress(section(-99999), 1000)).toBe(1);
    expect(Number.isFinite(sectionProgress({ top: -10, height: 800 }, 800))).toBe(true);
  });
});

describe("viewProgress", () => {
  it("is 0 while the element is below the screen and 1 once it has risen 65% of the way up", () => {
    expect(viewProgress({ top: 1000 }, 1000)).toBe(0);
    expect(viewProgress({ top: 350 }, 1000)).toBe(1);
    expect(viewProgress({ top: -200 }, 1000)).toBe(1);
  });

  it("lets a delay make an element finish later than its neighbours", () => {
    expect(viewProgress({ top: 350 }, 1000, 100)).toBeLessThan(1);
    expect(viewProgress({ top: 350 }, 1000, 100)).toBeGreaterThan(0.8);
  });
});

describe("stepVisibility", () => {
  const N = 4;

  it("shows the first step from the very start and the last one to the very end", () => {
    expect(stepVisibility(0, N, 0)).toBe(1);
    expect(stepVisibility(N - 1, N, 1)).toBe(1);
  });

  it("shows each step fully at the middle of its own part of the scroll", () => {
    for (let i = 0; i < N; i += 1) expect(stepVisibility(i, N, (i + 0.5) / N)).toBe(1);
  });

  it("never shows two steps at once, so the words never overlap", () => {
    for (let p = 0; p <= 1; p += 0.005) {
      const visible = Array.from({ length: N }, (_, i) => stepVisibility(i, N, p)).filter((v) => v > 0.05);
      expect(visible.length).toBeLessThanOrEqual(1);
    }
  });

  it("clamps to the 0 to 1 range", () => {
    for (let p = -0.2; p <= 1.2; p += 0.05) {
      for (let i = 0; i < N; i += 1) {
        const v = stepVisibility(i, N, p);
        expect(v).toBeGreaterThanOrEqual(0);
        expect(v).toBeLessThanOrEqual(1);
      }
    }
    expect(clamp01(5)).toBe(1);
  });
});