import { lazy, Suspense, useEffect, useRef, useState } from "react";
import HowItWorks, { chipClass, STEPS } from "./HowItWorks";
import SceneBoundary from "./SceneBoundary";
import { useScrollProgress } from "../../hooks/useScroll";
import { prefersReducedMotion, webglAvailable } from "../../utils/device";
import { STEP_COUNT } from "../../utils/journey";
import { stepVisibility } from "../../utils/scrollMath";

// The 3D library is big, so it only loads when this section is actually drawn
const JourneyScene = lazy(() => import("./JourneyScene"));

/**
 * "How a drop works" as a pinned scene: the section is several screens tall and its content stays fixed
 * while scrolling flies a camera through four stations (queue, seat map, hold timer, ticket).
 */
const PinnedJourney = () => {
  const section = useRef(null);
  const progress = useRef(0); // read by the 3D scene every frame, so scrolling never re-renders React
  const panels = useRef([]);
  const [visible, setVisible] = useState(() => !("IntersectionObserver" in window));

  useScrollProgress(section, (p) => {
    progress.current = p;
    section.current.style.setProperty("--p", p.toFixed(4));
    panels.current.forEach((panel, i) => panel?.style.setProperty("--on", stepVisibility(i, STEP_COUNT, p).toFixed(3)));
  });

  useEffect(() => {
    if (!("IntersectionObserver" in window)) return undefined;
    const observer = new IntersectionObserver(([entry]) => setVisible(entry.isIntersecting), { rootMargin: "200px" });
    observer.observe(section.current);
    return () => observer.disconnect();
  }, []);

  return (
    <section className="journey" ref={section} aria-labelledby="how-it-works">
      <div className="journey-sticky">
        <SceneBoundary fallback={null}>
          <Suspense fallback={null}>
            <JourneyScene progressRef={progress} visible={visible} />
          </Suspense>
        </SceneBoundary>

        <div className="journey-copy">
          <h2 id="how-it-works">How a drop works</h2>
          <ol className="journey-steps">
            {STEPS.map((step, i) => (
              <li key={step.title} ref={(el) => (panels.current[i] = el)}>
                <span className="journey-num">0{i + 1}</span>
                <h3>{step.title}</h3>
                <p>{step.text}</p>
                <span className={chipClass(step)}>{step.chip}</span>
              </li>
            ))}
          </ol>
        </div>
        <div className="journey-rail" aria-hidden="true">
          <span />
        </div>
      </div>
    </section>
  );
};

/** Pinned 3D story where it can run; the plain four-step layout for reduced motion or no WebGL. */
const Journey = () => {
  const [pinned] = useState(() => webglAvailable() && !prefersReducedMotion());
  return pinned ? <PinnedJourney /> : <HowItWorks />;
};

export default Journey;