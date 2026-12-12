import { useCallback, useEffect, useRef, useState } from "react";
import { joinQueue, queueStatus } from "../api/waitingRoom";
import { errorMessage } from "../utils/format";

const POLL_MS = 2000;

/**
 * Waiting-room state machine for one event.
 * phase: checking -> idle -> waiting -> admitted -> expired (-> waiting again via join)
 * The backend keeps the truth, so a page refresh just re-reads the status.
 */
const useQueue = (eventId, userId) => {
  const [phase, setPhase] = useState("checking");
  const [position, setPosition] = useState(null);
  const [estimate, setEstimate] = useState(null);
  const [admission, setAdmission] = useState(null); // { token, until }
  const [error, setError] = useState(null);
  const misses = useRef(0);

  const apply = useCallback(({ admitted, admissionToken, tokenExpiresInSeconds, position: pos }, fromWaiting) => {
    if (admitted && admissionToken) {
      misses.current = 0;
      setAdmission({ token: admissionToken, until: Date.now() + (tokenExpiresInSeconds ?? 0) * 1000 });
      setPosition(null);
      setPhase("admitted");
    } else if (pos != null) {
      misses.current = 0;
      setPosition(pos);
      setPhase("waiting");
    } else if (fromWaiting) {
      // briefly neither queued nor admitted while a batch is let in: tolerate a few polls
      misses.current += 1;
      if (misses.current >= 3) setPhase("idle");
    } else {
      setPhase("idle");
    }
  }, []);

  // initial check (also resumes the right state after a page refresh)
  useEffect(() => {
    let alive = true;
    const check = async () => {
      try {
        const status = await queueStatus(eventId, userId);
        if (alive) apply(status, false);
      } catch (e) {
        if (!alive) return;
        setError(errorMessage(e));
        setPhase("idle");
      }
    };
    check();
    return () => {
      alive = false;
    };
  }, [eventId, userId, apply]);

  // poll while waiting
  useEffect(() => {
    if (phase !== "waiting") return undefined;
    const poll = async () => {
      try {
        apply(await queueStatus(eventId, userId), true);
      } catch (e) {
        setError(errorMessage(e));
      }
    };
    const id = setInterval(poll, POLL_MS);
    return () => clearInterval(id);
  }, [phase, eventId, userId, apply]);

  // the admission window is short: flip to expired when it runs out
  useEffect(() => {
    if (phase !== "admitted" || !admission) return undefined;
    const id = setTimeout(() => setPhase("expired"), Math.max(0, admission.until - Date.now()));
    return () => clearTimeout(id);
  }, [phase, admission]);

  const join = useCallback(async () => {
    setError(null);
    try {
      const { position: pos, estimatedWaitSeconds } = await joinQueue(eventId, userId);
      misses.current = 0;
      setPosition(pos);
      setEstimate(estimatedWaitSeconds);
      setPhase("waiting");
    } catch (e) {
      setError(errorMessage(e));
    }
  }, [eventId, userId]);

  const expire = useCallback(() => setPhase("expired"), []);

  return { phase, position, estimate, admission, error, join, expire };
};

export default useQueue;
