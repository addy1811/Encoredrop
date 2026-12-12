import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { useDispatch, useSelector } from "react-redux";
import { createOrder } from "../api/orders";
import { payWithRazorpay } from "../api/razorpay";
import CheckoutSummary from "../components/CheckoutSummary";
import ErrorBanner from "../components/ErrorBanner";
import useCountdown from "../hooks/useCountdown";
import { clearCheckout } from "../store/checkoutSlice";
import { errorMessage, formatMoney } from "../utils/format";

const CheckoutPage = () => {
  const checkout = useSelector((state) => state.checkout.current);
  const user = useSelector((state) => state.auth.user);
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const secs = useCountdown(checkout?.expiresAt ?? null);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState(null);

  if (!checkout) return <Navigate to="/events" replace />;
  const { eventId, seat, holdId, idempotencyKey } = checkout;
  const expired = secs <= 0;

  const pay = async () => {
    setSubmitting(true);
    setError(null);
    try {
      // The server takes the user from your login token and the price from the seat itself,
      // so only these four fields are sent. The idempotency key makes a retry return the same order.
      const order = await createOrder({
        idempotencyKey,
        eventId,
        seatId: seat.id,
        holdId,
      });

      // Opens the Razorpay popup and reports the result to the server. Closing the popup throws,
      // and the buyer can simply press Pay again: the same order and payment attempt are reused.
      await payWithRazorpay({ orderId: order.id, name: user?.fullName, email: user?.email });

      // The checkout is cleared by OrderPage once it has loaded. Clearing it here would make this
      // page redirect to /events before the navigation to the order page finishes.
      // OrderPage polls until the order is CONFIRMED.
      navigate(`/orders/${order.id}`, { replace: true });
    } catch (e) {
      setError(
        e.response?.data?.error === "DUPLICATE_REQUEST"
          ? "Your order is already being processed. Press the button again."
          : e.response
            ? errorMessage(e)
            : e.message, // messages thrown by razorpay.js are already written for the user
      );
      setSubmitting(false);
    }
  };

  return (
    <div className="card narrow">
      <h1>Checkout</h1>
      <CheckoutSummary seat={seat} secs={secs} />
      <ErrorBanner message={error} />

      {expired ? (
        <>
          <ErrorBanner message="Your hold expired and the seat was released." />
          <Link className="btn primary" to={`/events/${eventId}`} onClick={() => dispatch(clearCheckout())}>
            Back to seats
          </Link>
        </>
      ) : (
        <button className="btn primary" onClick={pay} disabled={submitting}>
          {submitting ? "Processing…" : `Pay ${formatMoney(seat.priceCents)}`}
        </button>
      )}
      <p className="muted">Test mode: pay with card 4111 1111 1111 1111, any future expiry and any CVV.</p>
    </div>
  );
};

export default CheckoutPage;