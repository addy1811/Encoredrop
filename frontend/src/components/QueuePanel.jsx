import ErrorBanner from "./ErrorBanner";
import Spinner from "./Spinner";
import { formatClock } from "../utils/format";

/** What the waiting room is doing right now, with the matching action. */
const QueuePanel = ({ queue: { phase, position, estimate, error, join }, admittedSecs }) => (
  <div className="card queue">
    {phase === "checking" && <p className="muted">Checking your queue status…</p>}

    {phase === "idle" && (
      <div className="row between">
        <p>Join the waiting room to get a turn at picking a seat.</p>
        <button className="btn primary" onClick={join}>
          Join queue
        </button>
      </div>
    )}

    {phase === "waiting" && (
      <p>
        <Spinner /> You're in the queue. Position <strong>#{position}</strong>
        {estimate ? <span className="muted"> · about {estimate}s</span> : null}
      </p>
    )}

    {phase === "admitted" && (
      <p>
        <strong>You're in!</strong> Pick a seat within{" "}
        <strong className={admittedSecs <= 20 ? "danger" : ""}>{formatClock(admittedSecs)}</strong>
      </p>
    )}

    {phase === "expired" && (
      <div className="row between">
        <p>Your admission window ended.</p>
        <button className="btn primary" onClick={join}>
          Rejoin queue
        </button>
      </div>
    )}

    <ErrorBanner message={error} />
  </div>
);

export default QueuePanel;
