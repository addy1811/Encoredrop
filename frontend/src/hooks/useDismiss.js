import { useEffect } from "react";

/** While active, calls onDismiss("outside") for a press outside the element and onDismiss("escape") for the Escape key. */
const useDismiss = (ref, active, onDismiss) => {
  useEffect(() => {
    if (!active) return undefined;
    const onPointerDown = (event) => {
      if (!ref.current?.contains(event.target)) onDismiss("outside");
    };
    const onKeyDown = (event) => {
      if (event.key === "Escape") onDismiss("escape");
    };
    document.addEventListener("pointerdown", onPointerDown);
    document.addEventListener("keydown", onKeyDown);
    return () => {
      document.removeEventListener("pointerdown", onPointerDown);
      document.removeEventListener("keydown", onKeyDown);
    };
  }, [ref, active, onDismiss]);
};

export default useDismiss;