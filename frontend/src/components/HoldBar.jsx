import { formatMoney } from "../utils/format";

const HoldBar = ({ seat: { seatLabel, priceCents }, holding, onHold }) => (
  <div className="card row between sticky">
    <span>
      Seat <strong>{seatLabel}</strong> · {formatMoney(priceCents)}
    </span>
    <button className="btn primary" onClick={onHold} disabled={holding}>
      {holding ? "Holding…" : "Hold this seat"}
    </button>
  </div>
);

export default HoldBar;
