const ErrorBanner = ({ message }) =>
  message ? (
    <div className="banner error" role="alert">
      {message}
    </div>
  ) : null;

export default ErrorBanner;
