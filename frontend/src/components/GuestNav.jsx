import { useEffect, useState } from "react";
import { Link, useLocation } from "react-router-dom";

const MenuIcon = ({ open }) => (
  <svg width="22" height="22" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
    {open ? (
      <path d="M6 6l12 12M18 6L6 18" />
    ) : (
      <>
        <path d="M4 7h16" />
        <path d="M4 12h16" />
        <path d="M4 17h16" />
      </>
    )}
  </svg>
);

/** For visitors: two links, which collapse behind a menu button on small screens. */
const GuestNav = () => {
  const [open, setOpen] = useState(false);
  const { pathname } = useLocation();

  useEffect(() => {
    setOpen(false); // going to another page closes the menu
  }, [pathname]);

  return (
    <nav className="guest-nav" aria-label="Main">
      <button
        type="button"
        className="nav-toggle"
        aria-label={open ? "Close menu" : "Open menu"}
        aria-expanded={open}
        aria-controls="guest-links"
        onClick={() => setOpen(!open)}
      >
        <MenuIcon open={open} />
      </button>
      <ul id="guest-links" className={open ? "guest-links open" : "guest-links"}>
        <li>
          <Link to="/login">User</Link>
        </li>
        <li>
          <Link to="/organizer/login">Organizer</Link>
        </li>
      </ul>
    </nav>
  );
};

export default GuestNav;