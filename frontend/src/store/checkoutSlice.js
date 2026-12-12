import { createSlice } from "@reduxjs/toolkit";

const restore = () => {
  try {
    return JSON.parse(sessionStorage.getItem("checkout")) ?? null;
  } catch {
    return null;
  }
};

// current = { eventId, seat: {id, seatLabel, priceCents}, holdId, expiresAt, idempotencyKey }
const slice = createSlice({
  name: "checkout",
  initialState: () => ({ current: restore() }),
  reducers: {
    setCheckout: (state, { payload }) => {
      state.current = payload;
    },
    clearCheckout: (state) => {
      state.current = null;
    },
  },
});

export const { setCheckout, clearCheckout } = slice.actions;
export default slice.reducer;
