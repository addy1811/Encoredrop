import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { listEvents } from "../../api/events";
import { formatDateTime, toMillis } from "../../utils/format";
import Reveal from "./Reveal";

const MAX_SHOWN = 3;

const saleLabel = ({ dropTime }) =>
  toMillis(dropTime) <= Date.now() ? "On sale now" : `On sale ${formatDateTime(dropTime)}`;

const Ticket = ({ event }) => (
  <Link className="ticket" to={`/events/${event.id}`}>
    <div className="ticket-main">
      <h3>{event.name}</h3>
      <p>{event.venue}</p>
      <p className="ticket-date">{formatDateTime(event.eventTime)}</p>
    </div>
    <div className={`ticket-stub${toMillis(event.dropTime) <= Date.now() ? " live" : ""}`}>{saleLabel(event)}</div>
  </Link>
);

const LiveDrops = () => {
  const [events, setEvents] = useState(null);
  const [failed, setFailed] = useState(false);

  useEffect(() => {
    let alive = true;
    const load = async () => {
      try {
        const data = await listEvents();
        if (alive) setEvents(Array.isArray(data) ? data : []);
      } catch {
        if (alive) setFailed(true);
      }
    };
    load();
    return () => {
      alive = false;
    };
  }, []);

  const upcoming = (events ?? [])
    .filter(({ status }) => status === "LIVE" || status === "SCHEDULED")
    .sort((a, b) => toMillis(a.eventTime) - toMillis(b.eventTime))
    .slice(0, MAX_SHOWN);

  return (
    <section className="home-section" aria-labelledby="coming-up">
      <Reveal as="h2" id="coming-up">
        Coming up
      </Reveal>
      {!events && !failed && <p className="home-muted">Loading events…</p>}
      {failed && <p className="home-muted">Events could not be loaded right now. Try again in a moment.</p>}
      {events && upcoming.length === 0 && (
        <p className="home-muted">No events are on sale yet. Organizers can create one in a few minutes.</p>
      )}
      <div className="tickets">
        {upcoming.map((event, i) => (
          <Reveal key={event.id} delay={i * 90}>
            <Ticket event={event} />
          </Reveal>
        ))}
      </div>
    </section>
  );
};

export default LiveDrops;