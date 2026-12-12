import { act, cleanup, render, screen } from "@testing-library/react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import Journey from "./Journey";
import { STEPS } from "./HowItWorks";
import { STEP_COUNT } from "../../utils/journey";

// Pretend the browser can draw WebGL, and replace the heavy 3D scene with a stub: this tests the pinned layout.
vi.mock("../../utils/device", () => ({ webglAvailable: () => true, prefersReducedMotion: () => false }));
vi.mock("./JourneyScene", () => ({ default: ({ progressRef }) => <div data-testid="scene" data-progress={progressRef.current} /> }));

let top;

beforeEach(() => {
  top = 0;
  window.innerHeight = 1000;
  vi.spyOn(Element.prototype, "getBoundingClientRect").mockImplementation(() => ({ top, height: 4600 }));
  // runs the callback at once; returns 0 ("nothing pending") like a frame that has already run
  vi.stubGlobal("requestAnimationFrame", (callback) => {
    callback(0);
    return 0;
  });
  vi.stubGlobal("cancelAnimationFrame", () => {});
});

afterEach(() => {
  cleanup();
  vi.restoreAllMocks();
  vi.unstubAllGlobals();
});

const scrollTo = (position) =>
  act(() => {
    top = position;
    window.dispatchEvent(new Event("scroll"));
  });

const panelOn = (title) => Number(screen.getByRole("heading", { name: title }).closest("li").style.getPropertyValue("--on"));

describe("pinned journey", () => {
  it("has exactly one panel per camera station", () => {
    expect(STEPS).toHaveLength(STEP_COUNT);
  });

  it("renders every step in the page, whichever one is showing", async () => {
    render(<Journey />);
    expect(await screen.findByRole("heading", { name: "How a drop works" })).toBeTruthy();
    STEPS.forEach(({ title }) => expect(screen.getByRole("heading", { name: title })).toBeTruthy());
    expect(await screen.findByTestId("scene")).toBeTruthy();
  });

  it("shows the first step at the top and passes the scroll position to the 3D scene", async () => {
    render(<Journey />);
    await screen.findByTestId("scene");

    expect(panelOn(STEPS[0].title)).toBe(1);
    expect(panelOn(STEPS[1].title)).toBe(0);
  });

  it("swaps to the right step as the reader scrolls, one at a time", async () => {
    render(<Journey />);
    await screen.findByTestId("scene");

    STEPS.forEach((step, i) => {
      scrollTo(-3600 * ((i + 0.5) / STEP_COUNT));
      STEPS.forEach(({ title }, j) => expect(panelOn(title)).toBe(i === j ? 1 : 0));
    });
  });

  it("fills the progress rail as you scroll", async () => {
    const { container } = render(<Journey />);
    await screen.findByTestId("scene");
    const section = container.querySelector("section.journey");

    expect(section.style.getPropertyValue("--p")).toBe("0.0000");
    scrollTo(-1800);
    expect(section.style.getPropertyValue("--p")).toBe("0.5000");
    scrollTo(-3600);
    expect(section.style.getPropertyValue("--p")).toBe("1.0000");
  });
});