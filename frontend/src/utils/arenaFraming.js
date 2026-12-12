// Where the camera sits so the whole arena fits, whatever shape the screen is.
export const WIDE_SCREEN = 1.3; // width / height above which the headline sits beside the arena

const WIDE = { position: [0, 16, 32], target: [0, 4, -9] };

/**
 * position and target for a screen of this shape, plus how far (as a share of the width) to slide the
 * picture to the right so the headline on the left never covers the stage.
 */
export const arenaFraming = (aspect) => {
  if (aspect >= WIDE_SCREEN) return { ...WIDE, shiftX: 0.12 };
  // on tall screens the arena is wider than the view, so back the camera away until it fits
  const back = Math.min(2.4, 1.7 / aspect);
  const [tx, ty, tz] = WIDE.target;
  const position = WIDE.position.map((value, i) => [tx, ty, tz][i] + (value - [tx, ty, tz][i]) * back);
  return { position, target: WIDE.target, shiftX: 0 };
};

/** How far to slide the scroll story out of the way of the text: sideways on wide screens, upward on tall ones. */
export const journeyShift = (aspect) => (aspect >= WIDE_SCREEN ? { shiftX: 0.12, shiftY: 0 } : { shiftX: 0, shiftY: 0.14 });