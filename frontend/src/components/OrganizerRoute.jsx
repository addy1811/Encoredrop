import { Navigate } from "react-router-dom";
import { useSelector } from "react-redux";
import NotFoundCard from "./NotFoundCard";
import { canCreateEvents } from "../utils/roles";

/** Like ProtectedRoute, but only organizers and admins get in. */
const OrganizerRoute = ({ children }) => {
  const { user, status, leftOnPurpose } = useSelector((state) => state.auth);

  if (status === "loading") return <p className="muted center">Loading…</p>;
  if (!user) return <Navigate to={leftOnPurpose ? "/" : "/organizer/login"} replace />;
  if (!canCreateEvents(user)) return <NotFoundCard message="This area is for organizers only." />;
  return children;
};

export default OrganizerRoute;