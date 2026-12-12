import { useCallback, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { useSelector } from "react-redux";
import { lookupUsers } from "../api/auth";
import { getSalesReport } from "../api/events";
import ErrorBanner from "../components/ErrorBanner";
import NotFoundCard from "../components/NotFoundCard";
import usePolling from "../hooks/usePolling";
import { errorMessage, formatDateTime, formatMoney, isUuid } from "../utils/format";
import { canCreateEvents } from "../utils/roles";

const REFRESH_MS = 5000;

const Stat = ({ label, value }) => (
  <div className="stat">
    <span className="muted">{label}</span>
    <strong>{value}</strong>
  </div>
);

const BuyerCell = ({ sale, buyers }) => {
  if (!sale.buyerUserId) return <span className="muted">Pre-sold</span>;
  const buyer = buyers[sale.buyerUserId];
  if (!buyer) return <span className="muted">Loading…</span>;
  return (
    <>
      {buyer.fullName} <span className="muted">({buyer.email})</span>
    </>
  );
};

const SalesReport = ({ eventId }) => {
  const [report, setReport] = useState(null);
  const [buyers, setBuyers] = useState({}); // userId -> { fullName, email }
  const [error, setError] = useState(null);
  const known = useRef({});

  const load = useCallback(async () => {
    try {
      const data = await getSalesReport(eventId);
      setReport(data);
      setError(null);

      // look up names only for buyers we have not seen yet
      const unknown = [...new Set(data.sales.map((sale) => sale.buyerUserId).filter(Boolean))].filter(
        (id) => !known.current[id],
      );
      if (unknown.length > 0) {
        const users = await lookupUsers(unknown);
        known.current = { ...known.current, ...Object.fromEntries(users.map((user) => [user.id, user])) };
        setBuyers(known.current);
      }
    } catch (e) {
      setError(errorMessage(e));
    }
  }, [eventId]);
  usePolling(load, REFRESH_MS);

  return (
    <div>
      <p>
        <Link to={`/events/${eventId}`}>← Back to the event</Link>
      </p>
      <h1>Sales log{report ? `: ${report.eventName}` : ""}</h1>
      <ErrorBanner message={error} />
      {!report && !error && <p className="muted">Loading sales…</p>}

      {report && (
        <>
          <div className="stats">
            <Stat label="Total tickets" value={report.totalSeats} />
            <Stat label="Sold" value={report.soldSeats} />
            <Stat label="In checkout" value={report.heldSeats} />
            <Stat label="Available" value={report.availableSeats} />
            <Stat label="Online revenue" value={formatMoney(report.onlineRevenueCents)} />
          </div>

          {report.sales.length === 0 ? (
            <p className="muted">No tickets sold yet.</p>
          ) : (
            <div className="card table-card">
              <table>
                <thead>
                  <tr>
                    <th>Seat</th>
                    <th>Buyer</th>
                    <th>Price</th>
                    <th>Sold at</th>
                  </tr>
                </thead>
                <tbody>
                  {report.sales.map((sale) => (
                    <tr key={sale.seatLabel}>
                      <td>{sale.seatLabel}</td>
                      <td>
                        <BuyerCell sale={sale} buyers={buyers} />
                      </td>
                      <td>{formatMoney(sale.priceCents)}</td>
                      <td>{formatDateTime(sale.soldAt) || "-"}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <p className="muted small">Refreshes every few seconds. Pre-sold seats were marked sold when the event was created.</p>
        </>
      )}
    </div>
  );
};

const SalesPage = () => {
  const { eventId } = useParams();
  const user = useSelector((state) => state.auth.user);

  if (!canCreateEvents(user)) return <NotFoundCard message="Only organizers can view sales." />;
  if (!isUuid(eventId)) return <NotFoundCard message="Event not found." />;
  return <SalesReport eventId={eventId} />;
};

export default SalesPage;