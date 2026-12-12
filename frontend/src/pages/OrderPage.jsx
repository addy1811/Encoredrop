import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useDispatch } from "react-redux";
import { getOrder } from "../api/orders";
import ErrorBanner from "../components/ErrorBanner";
import OrderResult from "../components/OrderResult";
import usePolling from "../hooks/usePolling";
import { clearCheckout } from "../store/checkoutSlice";
import { errorMessage, formatDateTime, formatMoney } from "../utils/format";

const FINAL_STATUSES = ["CONFIRMED", "COMPENSATED"];
const POLL_MS = 1500;
const SLOW_AFTER_MS = 30_000;

const OrderPage = () => {
  const { orderId } = useParams();
  const dispatch = useDispatch();
  const [order, setOrder] = useState(null);
  const [error, setError] = useState(null);
  const startedAt = useRef(Date.now());

  const load = useCallback(async () => {
    try {
      setOrder(await getOrder(orderId));
      setError(null);
    } catch (e) {
      setError(e.response?.status === 404 ? "Order not found." : errorMessage(e));
    }
  }, [orderId]);

  // an order exists now, so the finished checkout is no longer needed
  useEffect(() => {
    dispatch(clearCheckout());
  }, [dispatch]);

  const done = FINAL_STATUSES.includes(order?.status);
  usePolling(load, POLL_MS, !done); // stop polling once the order has a final status

  return (
    <div className="card narrow center">
      <ErrorBanner message={error} />
      {!order && !error && <p className="muted">Loading order…</p>}
      {order && <OrderResult order={order} slow={!done && Date.now() - startedAt.current > SLOW_AFTER_MS} />}
      {order && (
        <p className="muted small">
          Order {order.id.slice(0, 8)} · {formatMoney(order.amountCents)} · {formatDateTime(order.createdAt)}
        </p>
      )}
      <p>
        <Link to="/events">Back to events</Link>
      </p>
    </div>
  );
};

export default OrderPage;
