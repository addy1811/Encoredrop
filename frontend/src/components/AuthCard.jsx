/** The card every login and sign-up page sits in: a title, one line of help, the form, and links underneath. */
const AuthCard = ({ title, subtitle, footer, children }) => (
  <div className="auth-page">
    <div className="auth-card">
      <h1>{title}</h1>
      {subtitle && <p className="auth-sub">{subtitle}</p>}
      {children}
      {footer && <div className="auth-links">{footer}</div>}
    </div>
  </div>
);

export default AuthCard;