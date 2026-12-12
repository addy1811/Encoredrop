import { act, cleanup, render } from "@testing-library/react";
import { useRef } from "react";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { useLeaveProgress, useScrollProgress, useViewProgress } from "./useScroll";

let rect;

beforeEach(() => {
  rect = { top: 0, height: 4600 };
  window.innerHeight = 1000;
  vi.spyOn(Element.prototype, "getBoundingClientRect").mockImplementation(() => rect);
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

const scrollTo = (top) =>
  act(() => {
    rect = { ...rect, top };
    window.dispatchEvent(new Event("scroll"));
  });

describe("useScrollProgress", () => {
  const Probe = ({ onProgress }) => {
    const ref = useRef(null);
    useScrollProgress(ref, onProgress);
    return <section ref={ref} />;
  };

  it("reports the starting position straight away, then every scroll", () => {
    const seen = [];
    render(<Probe onProgress={(p) => seen.push(p)} />);
    expect(seen).toEqual([0]);

    scrollTo(-1800);
    scrollTo(-3600);
    expect(seen.at(-2)).toBe(0.5);
    expect(seen.at(-1)).toBe(1);
  });

  it("stops listening when the section goes away", () => {
    const seen = [];
    const { unmount } = render(<Probe onProgress={(p) => seen.push(p)} />);
    unmount();
    const before = seen.length;
    scrollTo(-1800);
    expect(seen).toHaveLength(before);
  });
});

describe("useViewProgress", () => {
  const Probe = ({ delay }) => {
    const ref = useRef(null);
    useViewProgress(ref, delay);
    return <div ref={ref} data-testid="box" />;
  };
  const p = (container) => container.querySelector("[data-testid=box]").style.getPropertyValue("--p");

  it("starts hidden below the fold, and is fully in once scrolled into view", () => {
    rect = { top: 1000, height: 200 };
    const { container } = render(<Probe />);
    expect(p(container)).toBe("0.000");

    scrollTo(350);
    expect(p(container)).toBe("1.000");
  });

  it("is fully visible straight away with reduced motion", () => {
    vi.stubGlobal("matchMedia", () => ({ matches: true }));
    rect = { top: 1000, height: 200 };
    const { container } = render(<Probe />);
    expect(p(container)).toBe("1.000");
  });
});

describe("useLeaveProgress", () => {
  const Probe = () => {
    const ref = useRef(null);
    useLeaveProgress(ref);
    return <div ref={ref} data-testid="hero" />;
  };

  it("grows from 0 to 1 as the hero scrolls out of sight", () => {
    rect = { top: 0, height: 900 };
    const { container } = render(<Probe />);
    const leave = () => container.querySelector("[data-testid=hero]").style.getPropertyValue("--leave");
    expect(leave()).toBe("0.000");

    scrollTo(-450);
    expect(leave()).toBe("0.500");
    scrollTo(-2000);
    expect(leave()).toBe("1.000");
  });
});