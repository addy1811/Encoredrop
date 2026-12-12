import { useEffect } from "react";
import { Route, Routes, useLocation } from "react-router-dom";
import { useDispatch, useSelector } from "react-redux";
import Navbar from "./components/Navbar";
import NotFoundCard from "./components/NotFoundCard";
import OrganizerRoute from "./components/OrganizerRoute";
import ProtectedRoute from "./components/ProtectedRoute";
import CheckoutPage from "./pages/CheckoutPage";
import CreateEventPage from "./pages/CreateEventPage";
import EventPage from "./pages/EventPage";
import EventsPage from "./pages/EventsPage";
import HomePage from "./pages/HomePage";
import LoginPage from "./pages/LoginPage";
import OrderPage from "./pages/OrderPage";
import ProfilePage from "./pages/ProfilePage";
import OrganizerDashboardPage from "./pages/OrganizerDashboardPage";
import OrganizerLoginPage from "./pages/OrganizerLoginPage";
import OrganizerRegisterPage from "./pages/OrganizerRegisterPage";
import RegisterPage from "./pages/RegisterPage";
import SalesPage from "./pages/SalesPage";
import { loadMe } from "./store/authSlice";

const guarded = (page) => <ProtectedRoute>{page}</ProtectedRoute>;

const App = () => {
  const dispatch = useDispatch();
  const status = useSelector((state) => state.auth.status);
  const onHome = useLocation().pathname === "/";

  // restore the session if a token is saved
  useEffect(() => {
    if (status === "loading") dispatch(loadMe());
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <>
      <Navbar />
      <main className={onHome ? "home-main" : "container"}>
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/organizer/login" element={<OrganizerLoginPage />} />
          <Route path="/organizer/register" element={<OrganizerRegisterPage />} />
          <Route path="/organizer" element={<OrganizerRoute><OrganizerDashboardPage /></OrganizerRoute>} />
          <Route path="/events" element={guarded(<EventsPage />)} />
          <Route path="/events/new" element={guarded(<CreateEventPage />)} />
          <Route path="/events/:eventId" element={guarded(<EventPage />)} />
          <Route path="/events/:eventId/sales" element={guarded(<SalesPage />)} />
          <Route path="/profile" element={guarded(<ProfilePage />)} />
          <Route path="/checkout" element={guarded(<CheckoutPage />)} />
          <Route path="/orders/:orderId" element={guarded(<OrderPage />)} />
          <Route path="*" element={<NotFoundCard />} />
        </Routes>
      </main>
    </>
  );
};

export default App;