import { createAsyncThunk, createSlice } from "@reduxjs/toolkit";
import * as authApi from "../api/auth";
import { tokenStore } from "../api/client";
import { errorMessage } from "../utils/format";

// Logs in, then loads the profile: we need the user id for the waiting room and orders
const signIn = async (email, password) => {
  tokenStore.save(await authApi.loginUser(email, password));
  return authApi.fetchMe();
};

export const login = createAsyncThunk("auth/login", async ({ email, password }, { rejectWithValue }) => {
  try {
    return await signIn(email, password);
  } catch (e) {
    tokenStore.clear();
    return rejectWithValue(e.response?.status === 401 ? "Invalid email or password." : errorMessage(e));
  }
});

export const register = createAsyncThunk(
  "auth/register",
  async ({ email, password, fullName }, { rejectWithValue }) => {
    try {
      await authApi.registerUser({ email, password, fullName });
      return await signIn(email, password);
    } catch (e) {
      tokenStore.clear();
      return rejectWithValue(e.response?.status === 409 ? "That email is already registered." : errorMessage(e));
    }
  },
);

export const registerOrganizer = createAsyncThunk(
  "auth/registerOrganizer",
  async ({ email, password, fullName, inviteCode }, { rejectWithValue }) => {
    try {
      await authApi.registerOrganizer({ email, password, fullName, inviteCode });
      return await signIn(email, password);
    } catch (e) {
      tokenStore.clear();
      const status = e.response?.status;
      if (status === 403) return rejectWithValue("Invalid organizer invite code.");
      if (status === 409) return rejectWithValue("That email is already registered.");
      return rejectWithValue(errorMessage(e));
    }
  },
);

// Failures are reported to the profile page itself (via unwrap), not stored in the shared login error.
export const updateProfile = createAsyncThunk("auth/updateProfile", async (changes, { rejectWithValue }) => {
  try {
    return await authApi.updateMe(changes);
  } catch (e) {
    return rejectWithValue(
      e.response?.data?.error === "INCORRECT_PASSWORD" ? "Current password is incorrect." : errorMessage(e),
    );
  }
});

export const loadMe = createAsyncThunk("auth/loadMe", async (_, { rejectWithValue }) => {
  try {
    return await authApi.fetchMe();
  } catch (e) {
    tokenStore.clear();
    return rejectWithValue(errorMessage(e));
  }
});

const slice = createSlice({
  name: "auth",
  // "loading" only while restoring a saved session on first load
  // leftOnPurpose: the person chose Log out (as opposed to their session expiring), so guarded pages send them home
  initialState: () => ({ user: null, status: tokenStore.access ? "loading" : "ready", error: null, leftOnPurpose: false }),
  reducers: {
    loggedOut: (state) => {
      state.user = null;
      state.status = "ready";
      state.error = null;
    },
    signedOutByUser: (state) => {
      state.user = null;
      state.status = "ready";
      state.error = null;
      state.leftOnPurpose = true;
    },
    clearError: (state) => {
      state.error = null;
    },
  },
  extraReducers: (builder) => {
    const signedIn = (state, { payload }) => {
      state.leftOnPurpose = false;
      state.user = payload;
      state.status = "ready";
      state.error = null;
    };
    const failed = (state, { payload }) => {
      state.user = null;
      state.status = "ready";
      state.error = payload || "Something went wrong.";
    };
    builder
      .addCase(login.fulfilled, signedIn)
      .addCase(register.fulfilled, signedIn)
      .addCase(registerOrganizer.fulfilled, signedIn)
      .addCase(loadMe.fulfilled, signedIn)
      .addCase(updateProfile.fulfilled, (state, { payload }) => {
        state.user = payload;
      })
      .addCase(login.rejected, failed)
      .addCase(register.rejected, failed)
      .addCase(registerOrganizer.rejected, failed)
      .addCase(loadMe.rejected, (state) => {
        state.user = null;
        state.status = "ready";
      });
  },
});

export const { loggedOut, signedOutByUser, clearError } = slice.actions;
export const logout = () => (dispatch) => {
  tokenStore.clear();
  dispatch(loggedOut());
};
export default slice.reducer;

/** The Log out button: ends the session and remembers it was deliberate, so the visitor lands on the home page. */
export const signOut = () => (dispatch) => {
  tokenStore.clear();
  dispatch(signedOutByUser());
};