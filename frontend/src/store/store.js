import { configureStore } from "@reduxjs/toolkit";
import authReducer, { logout } from "./authSlice";
import checkoutReducer from "./checkoutSlice";
import { setAuthFailureHandler } from "../api/client";

// A factory (not a singleton) so tests can start every test with a fresh store
export const createStore = () => {
  const store = configureStore({ reducer: { auth: authReducer, checkout: checkoutReducer } });

  // Keep an in-progress checkout across page refreshes (cleared when the tab closes)
  store.subscribe(() => {
    const { current } = store.getState().checkout;
    if (current) sessionStorage.setItem("checkout", JSON.stringify(current));
    else sessionStorage.removeItem("checkout");
  });

  // A failed token refresh signs the user out
  setAuthFailureHandler(() => store.dispatch(logout()));
  return store;
};
