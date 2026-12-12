import { useEffect, useState } from "react";

const remaining = (targetMs) => (targetMs == null ? 0 : Math.max(0, Math.ceil((targetMs - Date.now()) / 1000)));

/** Whole seconds remaining until targetMs (epoch millis). 0 when null or in the past. */
const useCountdown = (targetMs) => {
  const [secs, setSecs] = useState(() => remaining(targetMs));
  useEffect(() => {
    setSecs(remaining(targetMs));
    const id = setInterval(() => setSecs(remaining(targetMs)), 500);
    return () => clearInterval(id);
  }, [targetMs]);
  return secs;
};

export default useCountdown;
