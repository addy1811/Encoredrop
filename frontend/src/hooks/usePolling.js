import { useEffect, useRef } from "react";

/** Calls fn immediately and then every intervalMs while enabled. Always uses the latest fn. */
const usePolling = (fn, intervalMs, enabled = true) => {
  const latest = useRef(fn);
  useEffect(() => {
    latest.current = fn;
  }, [fn]);

  useEffect(() => {
    if (!enabled) return undefined;
    const tick = () => latest.current();
    tick();
    const id = setInterval(tick, intervalMs);
    return () => clearInterval(id);
  }, [intervalMs, enabled]);
};

export default usePolling;
