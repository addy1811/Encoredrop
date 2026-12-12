import { useEffect, useLayoutEffect, useRef } from "react";
import { prefersReducedMotion } from "../utils/device";
import { clamp01, sectionProgress, viewProgress } from "../utils/scrollMath";

const useLatest = (value) => {
  const ref = useRef(value);
  useEffect(() => {
    ref.current = value;
  });
  return ref;
};

/** Runs onUpdate(rect, viewportHeight) on mount, on scroll and on resize, at most once per frame. */
const useScrollSync = (ref, onUpdate) => {
  const latest = useLatest(onUpdate);
  useLayoutEffect(() => {
    const element = ref.current;
    if (!element) return undefined;

    let frame = 0;
    const update = () => {
      frame = 0;
      latest.current(element.getBoundingClientRect(), window.innerHeight);
    };
    const schedule = () => {
      if (!frame) frame = requestAnimationFrame(update);
    };

    update(); // set the starting state before the first paint
    window.addEventListener("scroll", schedule, { passive: true });
    window.addEventListener("resize", schedule);
    return () => {
      cancelAnimationFrame(frame);
      window.removeEventListener("scroll", schedule);
      window.removeEventListener("resize", schedule);
    };
  }, [ref, latest]);
};

/** For a tall pinned section: onProgress(p) with p from 0 to 1 as the reader scrolls through it. */
export const useScrollProgress = (ref, onProgress) =>
  useScrollSync(ref, (rect, viewportHeight) => onProgress(sectionProgress(rect, viewportHeight)));

/**
 * Sets the CSS variable --p on the element: 0 while it is below the screen, 1 once it has risen into view.
 * Written straight to the element, so scrolling never re-renders React. Reduced motion means --p stays 1.
 */
export const useViewProgress = (ref, delay = 0) =>
  useScrollSync(ref, (rect, viewportHeight) => {
    const p = prefersReducedMotion() ? 1 : viewProgress(rect, viewportHeight, delay);
    ref.current.style.setProperty("--p", p.toFixed(3));
  });

/** Sets --leave on the element: 0 while it fills the screen, 1 once it has scrolled fully away. */
export const useLeaveProgress = (ref) =>
  useScrollSync(ref, (rect) => {
    const leave = prefersReducedMotion() ? 0 : clamp01(-rect.top / Math.max(1, rect.height));
    ref.current.style.setProperty("--leave", leave.toFixed(3));
  });