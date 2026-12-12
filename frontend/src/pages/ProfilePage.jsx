import { useState } from "react";
import { useDispatch, useSelector } from "react-redux";
import Avatar from "../components/Avatar";
import ErrorBanner from "../components/ErrorBanner";
import Field from "../components/Field";
import { updateProfile } from "../store/authSlice";
import { canCreateEvents } from "../utils/roles";

const NO_PASSWORDS = { current: "", next: "", confirm: "" };

const ProfilePage = () => {
  const dispatch = useDispatch();
  const user = useSelector((state) => state.auth.user);
  const [fullName, setFullName] = useState(user.fullName);
  const [passwords, setPasswords] = useState(NO_PASSWORDS);
  const [error, setError] = useState(null);
  const [saved, setSaved] = useState(false);
  const [saving, setSaving] = useState(false);

  const touch = (change) => {
    setSaved(false);
    setError(null);
    change();
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSaved(false);

    const name = fullName.trim();
    if (!name || name.length > 255) return setError("Enter your name (up to 255 characters).");

    const changes = {};
    if (name !== user.fullName) changes.fullName = name;

    if (passwords.current || passwords.next || passwords.confirm) {
      if (!passwords.current) return setError("Enter your current password to set a new one.");
      if (passwords.next.length < 8 || passwords.next.length > 72) return setError("New password must be 8 to 72 characters.");
      if (passwords.next !== passwords.confirm) return setError("The new passwords do not match.");
      changes.currentPassword = passwords.current;
      changes.newPassword = passwords.next;
    }
    if (Object.keys(changes).length === 0) return setError("Nothing to update yet.");

    setSaving(true);
    setError(null);
    try {
      await dispatch(updateProfile(changes)).unwrap();
      setPasswords(NO_PASSWORDS);
      setSaved(true);
    } catch (message) {
      setError(typeof message === "string" ? message : "Could not save your changes. Try again.");
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="card profile-card">
      <div className="profile-head">
        <Avatar name={user.fullName} big />
        <div>
          <h1>{user.fullName}</h1>
          <p className="muted">{user.email}</p>
        </div>
        {canCreateEvents(user) && <span className="badge live">{user.role}</span>}
      </div>

      <form onSubmit={handleSubmit}>
        <Field label="Full name" maxLength={255} value={fullName} onChange={(e) => touch(() => setFullName(e.target.value))} />

        <div className="profile-section">
          <h2>Change password</h2>
          <p className="muted small">Leave these empty to keep your current password.</p>
          <Field
            label="Current password"
            type="password"
            autoComplete="current-password"
            value={passwords.current}
            onChange={(e) => touch(() => setPasswords({ ...passwords, current: e.target.value }))}
          />
          <Field
            label="New password (8-72 characters)"
            type="password"
            autoComplete="new-password"
            value={passwords.next}
            onChange={(e) => touch(() => setPasswords({ ...passwords, next: e.target.value }))}
          />
          <Field
            label="Repeat new password"
            type="password"
            autoComplete="new-password"
            value={passwords.confirm}
            onChange={(e) => touch(() => setPasswords({ ...passwords, confirm: e.target.value }))}
          />
        </div>

        <ErrorBanner message={error} />
        {saved && (
          <div className="banner success" role="status">
            Profile updated.
          </div>
        )}
        <button className="btn primary" disabled={saving}>
          {saving ? "Saving…" : "Save changes"}
        </button>
      </form>
    </div>
  );
};

export default ProfilePage;