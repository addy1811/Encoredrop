import { useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { useDispatch, useSelector } from "react-redux";
import { clearError, registerOrganizer } from "../store/authSlice";
import AuthCard from "../components/AuthCard";
import AuthField from "../components/AuthField";
import ErrorBanner from "../components/ErrorBanner";
import PasswordField from "../components/PasswordField";
import { canCreateEvents } from "../utils/roles";

const OrganizerRegisterPage = () => {
  const dispatch = useDispatch();
  const navigate = useNavigate();
  const { user, error } = useSelector((state) => state.auth);
  const [form, setForm] = useState({ fullName: "", email: "", password: "", inviteCode: "" });
  const [localError, setLocalError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (canCreateEvents(user)) return <Navigate to="/organizer" replace />;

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
      registerOrganizer({
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        password: form.password,
        inviteCode: form.inviteCode.trim(),
      }),
    );
    setSubmitting(false);
    if (registerOrganizer.fulfilled.match(result)) navigate("/organizer", { replace: true });
  };

  return (
    <AuthCard
      title="Organizer sign up"
      subtitle="You need the invite code from whoever runs this site."
      footer={
        <p>
          Already an organizer? <Link to="/organizer/login">Organizer log in</Link>
        </p>
      }
    >
      <ErrorBanner message={localError || error} />
      <form className="auth-form" onSubmit={handleSubmit}>
        <AuthField label="Full name" autoComplete="name" required maxLength={255} value={form.fullName} onChange={update("fullName")} />
        <AuthField label="Email" type="email" autoComplete="email" required value={form.email} onChange={update("email")} />
        <PasswordField label="Password (8-72 characters)" autoComplete="new-password" required value={form.password} onChange={update("password")} />
        <AuthField label="Organizer invite code" type="password" autoComplete="off" required value={form.inviteCode} onChange={update("inviteCode")} />
        <button className="btn primary auth-submit" disabled={submitting}>
          {submitting ? "Creating account…" : "Sign up as organizer"}
        </button>
      </form>
    </AuthCard>
  );
};

export default OrganizerRegisterPage;