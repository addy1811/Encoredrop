export const clamp01 = (x) => Math.min(1, Math.max(0, x));

/** 0 until x reaches a, 1 from b onward, with a smooth ease between. */
export const smoothstep = (a, b, x) => {
  const t = clamp01((x - a) / (b - a));
  return t * t * (3 - 2 * t);
};

/**
 * How far through a tall, pinned section the reader has scrolled: 0 when its top reaches the top of the
 * screen, 1 when its bottom reaches the bottom of the screen.
 */
export const sectionProgress = ({ top, height }, viewportHeight) =>
  clamp01(-top / Math.max(1, height - viewportHeight));

/**
 * How far an element has risen into view: 0 while its top is at the bottom edge of the screen,
 * 1 once its top has climbed 65% of the way up. delay (in pixels) makes it finish later, for staggering.
 */
export const viewProgress = ({ top }, viewportHeight, delay = 0) =>
  clamp01((viewportHeight - top - delay) / (viewportHeight * 0.65));

/**
 * How visible step i of n should be at scroll progress p. The first step is visible from the start and the
 * last stays visible to the end; the ones in between fade in and out around their own part of the scroll.
 */
export const stepVisibility = (i, n, p) => {
  const center = (i + 0.5) / n;
  const half = 0.5 / n;
  const fadeIn = i === 0 ? 1 : smoothstep(center - half, center - half / 2, p);
  const fadeOut = i === n - 1 ? 1 : 1 - smoothstep(center + half / 2, center + half, p);
  return fadeIn * fadeOut;
};