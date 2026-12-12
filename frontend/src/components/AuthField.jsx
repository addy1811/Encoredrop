/** A roomy input whose name is its placeholder. The same text is its accessible name for screen readers. */
const AuthField = ({ label, ...inputProps }) => (
  <input className="auth-input" aria-label={label} placeholder={label} {...inputProps} />
);

export default AuthField;