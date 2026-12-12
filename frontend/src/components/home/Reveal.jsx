import { useRef } from "react";
import { useViewProgress } from "../../hooks/useScroll";

/**
 * Wraps content that tilts and slides in from depth as it scrolls into view (see .reveal-* in home.css).
 * variant: up, left, right or zoom. delay (px) staggers siblings so they land one after another.
 */
const Reveal = ({ as: Tag = "div", variant = "up", delay = 0, className = "", children, ...rest }) => {
  const ref = useRef(null);
  useViewProgress(ref, delay);

  return (
    <Tag ref={ref} className={`reveal reveal-${variant} ${className}`.trim()} {...rest}>
      {children}
    </Tag>
  );
};

export default Reveal;