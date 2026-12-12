import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { useSelector } from "react-redux";
import { listEvents } from "../api/events";
import ErrorBanner from "../components/ErrorBanner";
import { errorMessage, formatDateTime } from "../utils/format";

const OrganizerEventRow = ({ event: { id, name, venue, status, eventTime, dropTime } }) => (
  <div className="card row between">
    <div>
      <h2>{name}</h2>
      <p>{venue}</p>
      <p className="muted small">
        Event: {formatDateTime(eventTime)} · On sale: {formatDateTime(dropTime)}
      </p>
    </div>
    <div className="row">
      <span className={`badge ${String(status).toLowerCase()}`}>{status}</span>
      <Link className="btn" to={`/events/${id}`}>
        Seat map
      </Link>
      <Link className="btn primary" to={`/events/${id}/sales`}>
        Sales log
      </Link>
    </div>
  </div>
);

/** An organizer sees their own events; an admin sees all of them. */
const OrganizerDashboardPage = () => {
  const user = useSelector((state) => state.auth.user);
  const [events, setEvents] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let alive = true;
    const load = async () => {
      try {
        const data = await listEvents();
        if (alive) setEvents(data);
      } catch (e) {
        if (alive) setError(errorMessage(e));
      }
    };
    load();
    return () => {
      alive = false;
    };
  }, []);

  const mine = events?.filter((event) => user.role === "ADMIN" || event.organizerId === user.id);

  return (
    <div>
      <div className="row between">
        <h1>Organizer dashboard</h1>
        <Link className="btn primary" to="/events/new">
          Create event
        </Link>
      </div>
      <p className="muted">Signed in as {user.fullName}</p>

      <ErrorBanner message={error} />
      {!events && !error && <p className="muted">Loading your events…</p>}
      {mine?.length === 0 && <p className="muted">You have not created any events yet.</p>}
      {mine?.map((event) => (
        <OrganizerEventRow key={event.id} event={event} />
      ))}
    </div>
  );
};

export default OrganizerDashboardPage;