import { lazy, Suspense, useEffect, useRef, useState } from "react";
import SceneBoundary from "./SceneBoundary";
import SeatBowlFallback from "./SeatBowlFallback";
import { prefersReducedMotion, webglAvailable } from "../../utils/device";

// The 3D library is big, so it loads only when the home page actually draws the arena
const SeatBowl = lazy(() => import("./SeatBowl"));

const ArenaView = ({ sourceRef }) => {
  const [use3d] = useState(webglAvailable);
  const [reducedMotion] = useState(prefersReducedMotion);
  const [visible, setVisible] = useState(true);
  const wrapper = useRef(null);

  useEffect(() => {
    if (!wrapper.current || !("IntersectionObserver" in window)) return undefined;
    const observer = new IntersectionObserver(([entry]) => setVisible(entry.isIntersecting));
    observer.observe(wrapper.current);
    return () => observer.disconnect();
  }, []);

  return (
    <div
      ref={wrapper}
      className="arena"
      role="img"
      aria-label="An arena of about 900 seats. Seats light up as you move across them and sell out one by one."
    >
      {use3d ? (
        <SceneBoundary fallback={<SeatBowlFallback />}>
          <Suspense fallback={<SeatBowlFallback />}>
            <SeatBowl sourceRef={sourceRef} visible={visible} reducedMotion={reducedMotion} />
          </Suspense>
        </SceneBoundary>
      ) : (
        <SeatBowlFallback />
      )}
    </div>
  );
};

export default ArenaView;