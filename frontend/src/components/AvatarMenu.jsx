import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import { useDispatch } from "react-redux";
import Avatar from "./Avatar";
import useDismiss from "../hooks/useDismiss";
import { signOut } from "../store/authSlice";
import { canCreateEvents } from "../utils/roles";

/** The profile picture in the navbar. Pressing it opens Events, Update profile details and Log out. */
const AvatarMenu = ({ user }) => {
  const dispatch = useDispatch();
  const { pathname } = useLocation();
  const [open, setOpen] = useState(false);
  const wrapper = useRef(null);
  const button = useRef(null);

  const close = useCallback((reason) => {
    setOpen(false);
    if (reason === "escape") button.current?.focus();
  }, []);
  useDismiss(wrapper, open, close);

  useEffect(() => {
    setOpen(false); // going to another page closes the menu
  }, [pathname]);

  const handleLogout = () => {
    setOpen(false);
    dispatch(signOut()); // the page's login guard then sends you to the home page
  };

  return (
    <div className="avatar-menu" ref={wrapper}>
      <button
        ref={button}
        type="button"
        className="avatar-button"
        aria-label="Account menu"
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen(!open)}
      >
        <Avatar name={user.fullName} />
      </button>

      {open && (
        <div className="menu" role="menu" aria-label="Account">
          <div className="menu-head">
            <Avatar name={user.fullName} big />
            <div>
              <strong>{user.fullName}</strong>
              <span className="muted small">{user.email}</span>
              {canCreateEvents(user) && <span className="badge live">{user.role}</span>}
            </div>
          </div>
          <Link className="menu-item" role="menuitem" to="/events">
            Events
          </Link>
          {canCreateEvents(user) && (
            <Link className="menu-item" role="menuitem" to="/organizer">
              Organizer dashboard
            </Link>
          )}
          <Link className="menu-item" role="menuitem" to="/profile">
            Update profile details
          </Link>
          <button type="button" className="menu-item logout" role="menuitem" onClick={handleLogout}>
            Log out
          </button>
        </div>
      )}
    </div>
  );
};

export default AvatarMenu;