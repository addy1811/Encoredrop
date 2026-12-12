import { Link } from "react-router-dom";
import { useSelector } from "react-redux";
import AvatarMenu from "./AvatarMenu";
import GuestNav from "./GuestNav";
import EncoreDropLogo from "../assets/encoredrop.png"

const Navbar = () => {
  const { user, status } = useSelector((state) => state.auth);

  return (
    <header className="navbar">
      <Link to="/" className="brand">
       <img src={EncoreDropLogo} alt="EncoreDrop Logo" width={40}/>
      </Link>
      {user ? <AvatarMenu user={user} /> : status !== "loading" && <GuestNav />}
    </header>
  );
};

export default Navbar;