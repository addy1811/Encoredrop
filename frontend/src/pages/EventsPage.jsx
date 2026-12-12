import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { useSelector } from "react-redux";
import { listEvents } from "../api/events";
import ErrorBanner from "../components/ErrorBanner";
import EventCard from "../components/EventCard";
import OpenEventForm from "../components/OpenEventForm";
import { errorMessage } from "../utils/format";
import { canCreateEvents } from "../utils/roles";

const EventsPage = () => {
  const user = useSelector((state) => state.auth.user);
  const [events, setEvents] = useState(null);
  const [error, setError] = useState(null);
  const [endpointMissing, setEndpointMissing] = useState(false);

  useEffect(() => {
    let alive = true;
    const load = async () => {
      try {
        const data = await listEvents();
        if (alive) setEvents(data);
      } catch (e) {
        if (!alive) return;
        // Backend without GET /api/events: fall back to opening an event by id
        if ([404, 405].includes(e.response?.status)) setEndpointMissing(true);
        else setError(errorMessage(e));
      }
    };
    load();
    return () => {
      alive = false;
    };
  }, []);

  if (endpointMissing) return <OpenEventForm />;

  return (
    <div>
      <div className="row between">
        <h1>Upcoming events</h1>
        {canCreateEvents(user) && (
          <Link className="btn primary" to="/events/new">
            Create event
          </Link>
        )}
      </div>
      <ErrorBanner message={error} />
      {!events && !error && <p className="muted">Loading events…</p>}
      {events?.length === 0 && <p className="muted">No events yet.</p>}
      <div className="event-list">
        {events?.map((event) => (
          <EventCard key={event.id} event={event} />
        ))}
      </div>
    </div>
  );
};

export default EventsPage;