import { Link } from "react-router-dom";
import Spinner from "./Spinner";

/** The three states of an order: processing, confirmed, or failed (compensated). */
const OrderResult = ({ order, slow }) => {
  if (order.status === "CONFIRMED") {
    return (
      <>
        <div className="icon success">✓</div>
        <h1>You're going!</h1>
        <p>Your seat is confirmed. A confirmation has been sent.</p>
      </>
    );
  }

  if (order.status === "COMPENSATED") {
    return (
      <>
        <div className="icon fail">✕</div>
        <h1>Payment failed</h1>
        <p>You weren't charged and the seat was released.</p>
        <Link className="btn primary" to={`/events/${order.eventId}`}>
          Try again
        </Link>
      </>
    );
  }

  return (
    <>
      <Spinner big />
      <h1>Processing payment…</h1>
      {slow && <p className="muted">This is taking longer than usual. You can keep this page open.</p>}
    </>
  );
};

export default OrderResult;
