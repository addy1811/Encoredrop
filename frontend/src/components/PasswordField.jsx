import { useState } from "react";

/** A password input with a Show / Hide button inside the box. */
const PasswordField = ({ label, ...inputProps }) => {
  const [shown, setShown] = useState(false);

  return (
    <div className="password-field">
      <input
        className="auth-input"
        type={shown ? "text" : "password"}
        aria-label={label}
        placeholder={label}
        {...inputProps}
      />
      <button
        type="button"
        className="password-toggle"
        aria-label={shown ? "Hide password" : "Show password"}
        aria-pressed={shown}
        onClick={() => setShown(!shown)}
      >
        {shown ? "Hide" : "Show"}
      </button>
    </div>
  );
};

export default PasswordField;