import { useCallback, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { useDispatch, useSelector } from "react-redux";
import { holdSeat, listSeats } from "../api/events";
import ErrorBanner from "../components/ErrorBanner";
import HoldBar from "../components/HoldBar";
import NotFoundCard from "../components/NotFoundCard";
import QueuePanel from "../components/QueuePanel";
import SeatMap from "../components/SeatMap";
import useCountdown from "../hooks/useCountdown";
import usePolling from "../hooks/usePolling";
import useQueue from "../hooks/useQueue";
import { setCheckout } from "../store/checkoutSlice";
import { errorMessage, isUuid, toMillis, uuid } from "../utils/format";
import { canCreateEvents } from "../utils/roles";

const SEAT_POLL_MS = 4000;
const byLabel = (a, b) => a.seatLabel.localeCompare(b.seatLabel, undefined, { numeric: true });

const EventDetails = ({ eventId }) => {
  const user = useSelector((state) => state.auth.user);
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const queue = useQueue(eventId, user.id);
  const admittedSecs = useCountdown(queue.admission?.until ?? null);

  const [seats, setSeats] = useState(null);
  const [seatsError, setSeatsError] = useState(null);
  const [gone, setGone] = useState(false); // the event does not exist: stop asking the backend
  const [selectedId, setSelectedId] = useState(null);
  const [holding, setHolding] = useState(false);
  const [holdError, setHoldError] = useState(null);

  const loadSeats = useCallback(async () => {
    try {
      setSeats((await listSeats(eventId)).sort(byLabel));
      setSeatsError(null);
    } catch (e) {
      const missing = [400, 404].includes(e.response?.status);
      setGone(missing);
      setSeatsError(missing ? "Event not found." : errorMessage(e));
    }
  }, [eventId]);
  usePolling(loadSeats, SEAT_POLL_MS, !gone);

  const admitted = queue.phase === "admitted";
  const selected = seats?.find(({ id, status }) => id === selectedId && status === "AVAILABLE") ?? null;

  const holdSelected = async () => {
    setHolding(true);
    setHoldError(null);
    try {
      const { holdId, expiredAt } = await holdSeat(selected.id, queue.admission.token);
      const { id, seatLabel, priceCents } = selected;
      dispatch(
        setCheckout({
          eventId,
          seat: { id, seatLabel, priceCents },
          holdId,
          expiresAt: toMillis(expiredAt),
          idempotencyKey: uuid(), // generated once per checkout so retries/double-clicks are safe
        }),
      );
      navigate("/checkout");
    } catch (e) {
      const code = e.response?.data?.error;
      if (code === "INVALID_ADMISSION") {
        queue.expire();
        setHoldError("Your admission expired. Rejoin the queue to continue.");
      } else if (code === "SEAT_UNAVAILABLE") {
        setHoldError("Someone just took that seat. Pick another one.");
        setSelectedId(null);
        loadSeats();
      } else {
        setHoldError(errorMessage(e));
      }
    } finally {
      setHolding(false);
    }
  };

  return (
    <div>
      <p>
        <Link to="/events">← All events</Link>
      </p>
      <h1>Choose your seat</h1>
      {canCreateEvents(user) && (
        <p>
          <Link to={`/events/${eventId}/sales`}>View sales log →</Link>
        </p>
      )}

      {!gone && <QueuePanel queue={queue} admittedSecs={admittedSecs} />}

      <ErrorBanner message={seatsError} />
      {!seats && !seatsError && <p className="muted">Loading seats…</p>}
      {seats && <SeatMap seats={seats} selectedId={selected?.id} onSelect={setSelectedId} canSelect={admitted} />}

      <ErrorBanner message={holdError} />
      {selected && admitted && <HoldBar seat={selected} holding={holding} onHold={holdSelected} />}
    </div>
  );
};

const EventPage = () => {
  const { eventId } = useParams();
  return isUuid(eventId) ? <EventDetails eventId={eventId} /> : <NotFoundCard message="Event not found." />;
};

export default EventPage;