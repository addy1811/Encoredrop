import { useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useSelector } from "react-redux";
import { createEvent } from "../api/events";
import ErrorBanner from "../components/ErrorBanner";
import Field from "../components/Field";
import { buildEventPayload, emptyEventForm } from "../utils/eventForm";
import { errorMessage } from "../utils/format";
import { canCreateEvents } from "../utils/roles";

const CreateEventPage = () => {
  const user = useSelector((state) => state.auth.user);
  const navigate = useNavigate();
  const [form, setForm] = useState(emptyEventForm);
  const [error, setError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (!canCreateEvents(user)) {
    return (
      <div className="card narrow center">
        <h1>Organizers only</h1>
        <p>Only organizers can create events.</p>
        <Link className="btn primary" to="/events">
          Back to events
        </Link>
      </div>
    );
  }

  const update = (field) => (e) => {
    setError(null);
    setForm({ ...form, [field]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const { payload, error: invalid } = buildEventPayload(form);
    if (invalid) {
      setError(invalid);
      return;
    }
    setSubmitting(true);
    try {
      const event = await createEvent(payload);
      navigate(`/events/${event.id}`);
    } catch (err) {
      setError(errorMessage(err));
      setSubmitting(false);
    }
  };

  return (
    <div className="card form-card">
      <h1>Create event</h1>
      <ErrorBanner message={error} />
      <form onSubmit={handleSubmit} className="form-grid">
        <Field className="span-2" label="Event name" required maxLength={255} value={form.name} onChange={update("name")} />
        <Field className="span-2" label="Venue" required maxLength={255} value={form.venue} onChange={update("venue")} />
        <Field label="Event date & time" type="datetime-local" required value={form.eventTime} onChange={update("eventTime")} />
        <Field label="Tickets go on sale at" type="datetime-local" required value={form.dropTime} onChange={update("dropTime")} />
        <Field label="Number of tickets (1-1000)" type="number" min={1} max={1000} required value={form.seatCount} onChange={update("seatCount")} />
        <Field label="Price per ticket" type="number" min={0} step="0.01" required value={form.price} onChange={update("price")} />
        <Field className="span-2" label="Already sold when sales open (%, 0-90)" type="number" min={0} max={90} value={form.soldPercent} onChange={update("soldPercent")} />
        <button className="btn primary span-2" disabled={submitting}>
          {submitting ? "Creating event and seats…" : "Create event"}
        </button>
      </form>
      <p className="muted hint">
        Seats are generated in rows A to Z. The share you choose as already sold is picked at random.
      </p>
    </div>
  );
};

export default CreateEventPage;