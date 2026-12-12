import { useState } from "react";
import { useNavigate } from "react-router-dom";
import ErrorBanner from "./ErrorBanner";
import Field from "./Field";
import { isUuid } from "../utils/format";

/** Shown when the backend has no GET /api/events: open an event by its id. */
const OpenEventForm = () => {
  const navigate = useNavigate();
  const [eventId, setEventId] = useState(import.meta.env.VITE_DEFAULT_EVENT_ID || "");
  const [error, setError] = useState(null);

  const handleSubmit = (e) => {
    e.preventDefault();
    const id = eventId.trim();
    if (!isUuid(id)) {
      setError("That is not a valid event id. It looks like 6d0a887a-dfa4-45c7-a0e2-aae1c1509aed.");
      return;
    }
    navigate(`/events/${id}`);
  };

  return (
    <div className="card narrow">
      <h1>Open an event</h1>
      <p className="muted">
        The backend has no <code>GET /api/events</code> endpoint yet, so enter an event id.
      </p>
      <ErrorBanner message={error} />
      <form onSubmit={handleSubmit}>
        <Field
          label="Event id"
          value={eventId}
          onChange={(e) => {
            setError(null);
            setEventId(e.target.value);
          }}
          placeholder="uuid"
        />
        <button className="btn primary">Open</button>
      </form>
    </div>
  );
};

export default OpenEventForm;