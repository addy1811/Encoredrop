import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { useDispatch, useSelector } from "react-redux";
import { clearError, register } from "../store/authSlice";
import AuthCard from "../components/AuthCard";
import AuthField from "../components/AuthField";
import ErrorBanner from "../components/ErrorBanner";
import PasswordField from "../components/PasswordField";

const RegisterPage = () => {
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const { user, error } = useSelector((state) => state.auth);
  const [form, setForm] = useState({ fullName: "", email: "", password: "" });
  const [localError, setLocalError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (user) return <Navigate to="/events" replace />;

  const update = (field) => (e) => {
    dispatch(clearError());
    setLocalError(null);
    setForm({ ...form, [field]: e.target.value });
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (form.password.length < 8 || form.password.length > 72) {
      setLocalError("Password must be 8 to 72 characters.");
      return;
    }
    setSubmitting(true);
    const result = await dispatch(
      register({ fullName: form.fullName.trim(), email: form.email.trim(), password: form.password }),
    );
    setSubmitting(false);
    if (register.fulfilled.match(result)) navigate("/events", { replace: true });
  };

  return (
    <AuthCard
      title="Create account"
      subtitle="It takes a minute. Then you can join the line for the next drop."
      footer={
        <p>
          Already registered? <Link to="/login">Log in</Link>
        </p>
      }
    >
      <ErrorBanner message={localError || error} />
      <form className="auth-form" onSubmit={handleSubmit}>
        <AuthField label="Full name" autoComplete="name" required maxLength={255} value={form.fullName} onChange={update("fullName")} />
        <AuthField label="Email" type="email" autoComplete="email" required value={form.email} onChange={update("email")} />
        <PasswordField label="Password (8-72 characters)" autoComplete="new-password" required value={form.password} onChange={update("password")} />
        <button className="btn primary auth-submit" disabled={submitting}>
          {submitting ? "Creating…" : "Register"}
        </button>
      </form>
    </AuthCard>
  );
};

export default RegisterPage;