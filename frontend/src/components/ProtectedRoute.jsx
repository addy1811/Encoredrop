import { Navigate, useLocation } from "react-router-dom";
import { useSelector } from "react-redux";

const ProtectedRoute = ({ children }) => {
  const { user, status, leftOnPurpose } = useSelector((state) => state.auth);
  const location = useLocation();

  if (status === "loading") return <p className="muted center">Loading…</p>;
  // someone who just pressed Log out goes home; someone whose session ran out goes to log in again
  if (!user) return leftOnPurpose ? <Navigate to="/" replace /> : <Navigate to="/login" state={{ from: location }} replace />;
  return children;
};

export default ProtectedRoute;