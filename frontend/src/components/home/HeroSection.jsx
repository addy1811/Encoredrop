import { useRef } from "react";
import { Link } from "react-router-dom";
import { useSelector } from "react-redux";
import ArenaView from "./ArenaView";
import { useLeaveProgress } from "../../hooks/useScroll";
import { canCreateEvents } from "../../utils/roles";

/** Where the secondary button goes, or null when this visitor has no use for it (customers). */
export const organizerLink = (user) => {
  if (!user) return { to: "/organizer/register", label: "Organize an event" };
  if (canCreateEvents(user)) return { to: "/organizer", label: "Open your dashboard" };
  return null;
};

const HeroSection = () => {
  const user = useSelector((state) => state.auth.user);
  const heroRef = useRef(null);
  useLeaveProgress(heroRef); // sets --leave so the copy and arena drift apart as you scroll down
  const organizer = organizerLink(user);

  return (
    <section className="hero" ref={heroRef}>
      <ArenaView sourceRef={heroRef} />
      <div className="hero-copy">
        <h1>A fair line for every seat.</h1>
        <p className="hero-lede">
          Join one queue, get let in a few hundred at a time, and keep your seat for five minutes while you pay. No
          double-selling and no refresh races.
        </p>
        <div className="hero-actions">
          <Link className="btn primary big" to="/events">
            Browse events
          </Link>
          {organizer && (
            <Link className="btn big" to={organizer.to}>
              {organizer.label}
            </Link>
          )}
        </div>
      </div>
      <p className="hero-hint" aria-hidden="true">
        Move across the seats to hold them.
      </p>
    </section>
  );
};

export default HeroSection;