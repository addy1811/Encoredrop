import { Link } from "react-router-dom";
import { formatDateTime } from "../utils/format";

const EventCard = ({ event: { id, name, venue, status, eventTime, dropTime } }) => (
  <Link to={`/events/${id}`} className="card event-card">
    <div className="row between">
      <h2>{name}</h2>
      <span className={`badge ${String(status).toLowerCase()}`}>{status}</span>
    </div>
    <p>{venue}</p>
    <p className="muted">Event: {formatDateTime(eventTime)}</p>
    <p className="muted">Tickets on sale: {formatDateTime(dropTime)}</p>
  </Link>
);

export default EventCard;
