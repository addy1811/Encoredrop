import { Link } from "react-router-dom";

const NotFoundCard = ({ message = "Page not found." }) => (
  <div className="card narrow center">
    <h1>Not found</h1>
    <p>{message}</p>
    <Link className="btn primary" to="/events">
      Back to events
    </Link>
  </div>
);

export default NotFoundCard;