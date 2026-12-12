import { initials } from "../utils/format";

/** The profile picture: the person's initials on a white disc. */
const Avatar = ({ name, big = false }) => (
  <span className={big ? "avatar big" : "avatar"} aria-hidden="true">
    {initials(name)}
  </span>
);

export default Avatar;