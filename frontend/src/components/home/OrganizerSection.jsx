import { Link } from "react-router-dom";
import { useSelector } from "react-redux";
import { organizerLink } from "./HeroSection";
import Reveal from "./Reveal";

// Made-up buyers, only to show what the real sales log looks like
const SAMPLE_SALES = [
  { seat: "A-14", buyer: "Priya Nair", time: "10:02:11" },
  { seat: "B-3", buyer: "Sam Okafor", time: "10:02:09" },
  { seat: "A-7", buyer: "Lena Fischer", time: "10:02:04" },
  { seat: "C-21", buyer: "Marco Silva", time: "10:01:58" },
];

const OrganizerSection = () => {
  const user = useSelector((state) => state.auth.user);
  const action = organizerLink(user);

  return (
    <section className="home-section organizer" aria-labelledby="for-organizers">
      <Reveal variant="left">
        <h2 id="for-organizers">Run a drop in minutes</h2>
        <p>
          Create an event with up to 1,000 seats and choose how many start out sold. When tickets go on sale, watch the
          sales log fill in with who bought which seat.
        </p>
        {action && (
          <Link className="btn primary big" to={action.to}>
            {user ? action.label : "Sign up as an organizer"}
          </Link>
        )}
      </Reveal>

      <Reveal as="figure" variant="right" className="sample-log">
        <table>
          <caption className="sr-only">Sample sales log</caption>
          <thead>
            <tr>
              <th scope="col">Seat</th>
              <th scope="col">Buyer</th>
              <th scope="col">Time</th>
            </tr>
          </thead>
          <tbody>
            {SAMPLE_SALES.map(({ seat, buyer, time }) => (
              <tr key={seat}>
                <td>{seat}</td>
                <td>{buyer}</td>
                <td>{time}</td>
              </tr>
            ))}
          </tbody>
        </table>
        <figcaption>Sample data</figcaption>
      </Reveal>
    </section>
  );
};

export default OrganizerSection;