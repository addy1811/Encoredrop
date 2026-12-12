import { Link } from "react-router-dom";
import { useSelector } from "react-redux";
import Reveal from "./Reveal";

const ClosingCta = () => {
  const user = useSelector((state) => state.auth.user);

  return (
    <section className="home-section">
      <Reveal variant="zoom" className="closing">
        <h2>Seats go fast. The line is fair.</h2>
        <div className="hero-actions">
          <Link className="btn primary big" to="/events">
            Browse events
          </Link>
          {!user && (
            <Link className="btn big" to="/register">
              Create an account
            </Link>
          )}
        </div>
      </Reveal>
    </section>
  );
};

export default ClosingCta;