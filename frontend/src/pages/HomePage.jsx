import "../home.css";
import ClosingCta from "../components/home/ClosingCta";
import HeroSection from "../components/home/HeroSection";
import Journey from "../components/home/Journey";
import LiveDrops from "../components/home/LiveDrops";
import OrganizerSection from "../components/home/OrganizerSection";

const HomePage = () => (
  <div className="home">
    <HeroSection />
    <Journey />
    <LiveDrops />
    <OrganizerSection />
    <ClosingCta />
  </div>
);

export default HomePage;