import { useState } from "react";
import { Link, Navigate, useLocation, useNavigate } from "react-router-dom";
import { useDispatch, useSelector } from "react-redux";
import { clearError, login } from "../store/authSlice";
import AuthCard from "../components/AuthCard";
import AuthField from "../components/AuthField";
import ErrorBanner from "../components/ErrorBanner";
import PasswordField from "../components/PasswordField";

const LoginPage = () => {
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const location = useLocation();
  const { user, error } = useSelector((state) => state.auth);
  const [form, setForm] = useState({ email: "", password: "" });
  const [submitting, setSubmitting] = useState(false);

  const from = location.state?.from?.pathname || "/events";
  if (user) return <Navigate to={from} replace />;

  const update = (field) => (e) => {
    dispatch(clearError());
    setForm({ ...form, [field]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    const result = await dispatch(login({ email: form.email.trim(), password: form.password }));
    setSubmitting(false);
    if (login.fulfilled.match(result)) navigate(from, { replace: true });
  };

  return (
    <AuthCard
      title="Log in"
      subtitle="Welcome back. Log in to join the queue and buy tickets."
      footer={
        <>
          <p>
            No account? <Link to="/register">Register</Link>
          </p>
          <p>
            Organizing events? <Link to="/organizer/login">Organizer log in</Link>
          </p>
        </>
      }
    >
      <ErrorBanner message={error} />
      <form className="auth-form" onSubmit={handleSubmit}>
        <AuthField label="Email" type="email" autoComplete="email" required value={form.email} onChange={update("email")} />
        <PasswordField label="Password" autoComplete="current-password" required value={form.password} onChange={update("password")} />
        <button className="btn primary auth-submit" disabled={submitting}>
          {submitting ? "Logging in…" : "Log in"}
        </button>
      </form>
    </AuthCard>
  );
};

export default LoginPage;