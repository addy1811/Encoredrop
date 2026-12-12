import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { useDispatch, useSelector } from "react-redux";
import { clearError, login, logout } from "../store/authSlice";
import AuthCard from "../components/AuthCard";
import AuthField from "../components/AuthField";
import ErrorBanner from "../components/ErrorBanner";
import PasswordField from "../components/PasswordField";
import { canCreateEvents } from "../utils/roles";

const NOT_ORGANIZER = "That account is not an organizer account. Use the customer log in, or sign up as an organizer.";

const OrganizerLoginPage = () => {
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const { user, error } = useSelector((state) => state.auth);
  const [form, setForm] = useState({ email: "", password: "" });
  const [notOrganizer, setNotOrganizer] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  if (canCreateEvents(user)) return <Navigate to="/organizer" replace />;

  const update = (field) => (e) => {
    dispatch(clearError());
    setNotOrganizer(false);
    setForm({ ...form, [field]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    const result = await dispatch(login({ email: form.email.trim(), password: form.password }));
    setSubmitting(false);
    if (!login.fulfilled.match(result)) return;

    if (canCreateEvents(result.payload)) {
      navigate("/organizer", { replace: true });
    } else {
      dispatch(logout()); // a customer account must not stay signed in through this door
      setNotOrganizer(true);
    }
  };

  return (
    <AuthCard
      title="Organizer log in"
      subtitle="Create events and see who bought your tickets."
      footer={
        <>
          <p>
            New organizer? <Link to="/organizer/register">Sign up as an organizer</Link>
          </p>
          <p>
            Buying tickets? <Link to="/login">Customer log in</Link>
          </p>
        </>
      }
    >
      <ErrorBanner message={notOrganizer ? NOT_ORGANIZER : error} />
      <form className="auth-form" onSubmit={handleSubmit}>
        <AuthField label="Email" type="email" autoComplete="email" required value={form.email} onChange={update("email")} />
        <PasswordField label="Password" autoComplete="current-password" required value={form.password} onChange={update("password")} />
        <button className="btn primary auth-submit" disabled={submitting}>
          {submitting ? "Logging in…" : "Log in as organizer"}
        </button>
      </form>
    </AuthCard>
  );
};

export default OrganizerLoginPage;