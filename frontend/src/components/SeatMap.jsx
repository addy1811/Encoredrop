import { formatMoney } from "../utils/format";

const SeatLegend = () => (
  <div className="legend">
    <span><i className="dot available" /> Available</span>
    <span><i className="dot held" /> Held</span>
    <span><i className="dot sold" /> Sold</span>
  </div>
);

// "A-12" -> ["A", "12"]
const splitLabel = (label) => {
  const i = label.lastIndexOf("-");
  return i < 0 ? ["", label] : [label.slice(0, i), label.slice(i + 1)];
};

const groupByRow = (seats) => {
  const rows = new Map();
  seats.forEach((seat) => {
    const [row] = splitLabel(seat.seatLabel);
    if (!rows.has(row)) rows.set(row, []);
    rows.get(row).push(seat);
  });
  return [...rows];
};

const Seat = ({ seat: { seatLabel, priceCents, status }, selected, selectable, onSelect }) => (
  <button
    type="button"
    className={`seat ${status.toLowerCase()}${selected ? " selected" : ""}`}
    disabled={!selectable}
    onClick={onSelect}
    aria-label={seatLabel}
    title={`${seatLabel} · ${formatMoney(priceCents)} · ${status}`}
  >
    {splitLabel(seatLabel)[1]}
  </button>
);

/** Seats grouped into labelled rows (works for up to 1000 seats). Only AVAILABLE seats are clickable. */
const SeatMap = ({ seats, selectedId, onSelect, canSelect }) => (
  <>
    <SeatLegend />
    <div className="seat-grid">
      {groupByRow(seats).map(([row, rowSeats]) => (
        <div className="seat-row" key={row}>
          <span className="row-label">{row}</span>
          <div className="seat-row-seats">
            {rowSeats.map((seat) => (
              <Seat
                key={seat.id}
                seat={seat}
                selected={seat.id === selectedId}
                selectable={canSelect && seat.status === "AVAILABLE"}
                onSelect={() => onSelect(seat.id)}
              />
            ))}
          </div>
        </div>
      ))}
    </div>
    {!canSelect && <p className="muted">Seats can be selected once you're admitted.</p>}
  </>
);

export default SeatMap;