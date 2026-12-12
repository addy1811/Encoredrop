import { useMemo } from "react";
import { PALETTE } from "../../utils/palette";
import { buildSeatLayout } from "../../utils/seatLayout";

const FILL = { available: PALETTE.mint, sold: PALETTE.sold, held: PALETTE.amber };

/** A still top-down picture of the same arena: shown while the 3D scene loads, and when WebGL is unavailable. */
const SeatBowlFallback = () => {
  const seats = useMemo(buildSeatLayout, []);
  return (
    <svg className="arena-fallback" viewBox="-21 -20 42 23" preserveAspectRatio="xMidYMid slice" aria-hidden="true">
      <circle cx="0" cy="0" r="3.4" fill={PALETTE.amber} opacity="0.9" />
      <circle cx="0" cy="0" r="6.4" fill={PALETTE.amber} opacity="0.15" />
      {seats.map(({ id, x, z, sold }) => {
        const fill = id % 41 === 0 ? FILL.held : sold ? FILL.sold : FILL.available;
        return <circle key={id} cx={x} cy={z} r="0.24" fill={fill} />;
      })}
    </svg>
  );
};

export default SeatBowlFallback;