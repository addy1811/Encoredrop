import { formatClock, formatMoney } from "../utils/format";

const Line = ({ label, children }) => (
  <div className="row between">
    <span>{label}</span>
    <strong>{children}</strong>
  </div>
);

const CheckoutSummary = ({ seat: { seatLabel, priceCents }, secs }) => (
  <div className="summary">
    <Line label="Seat">{seatLabel}</Line>
    <Line label="Total">{formatMoney(priceCents)}</Line>
    <Line label="Seat held for">
      <span className={secs <= 30 ? "danger" : ""}>{secs <= 0 ? "expired" : formatClock(secs)}</span>
    </Line>
  </div>
);

export default CheckoutSummary;
