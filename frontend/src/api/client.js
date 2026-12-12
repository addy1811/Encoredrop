import axios from "axios";

// All requests go through the Spring Cloud Gateway (single entry point)
const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080/api",
});

const PUBLIC_PATHS = ["/auth/login", "/auth/register", "/auth/refresh"];

export const tokenStore = {
  get access() {
    return localStorage.getItem("accessToken");
  },
  get refresh() {
    return localStorage.getItem("refreshToken");
  },
  save: ({ accessToken, refreshToken }) => {
    localStorage.setItem("accessToken", accessToken);
    localStorage.setItem("refreshToken", refreshToken);
  },
  clear: () => {
    localStorage.removeItem("accessToken");
    localStorage.removeItem("refreshToken");
  },
};

// The store registers this so a failed token refresh signs the user out
let onAuthFailure = () => {};
export const setAuthFailureHandler = (handler) => {
  onAuthFailure = handler;
};

api.interceptors.request.use((config) => {
  const token = tokenStore.access;
  if (token && !PUBLIC_PATHS.includes(config.url)) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

// Concurrent 401s share one refresh request
let refreshing = null;
const refreshTokens = async (refreshToken) => {
  refreshing ??= axios
    .post(`${api.defaults.baseURL}/auth/refresh`, { refreshToken })
    .finally(() => {
      refreshing = null;
    });
  const { data } = await refreshing;
  tokenStore.save(data);
  return data;
};

// On a 401, refresh the access token once and retry the original request
api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const { config, response } = error;
    const retryable = response?.status === 401 && config && !config._retried && !PUBLIC_PATHS.includes(config.url);
    if (!retryable) throw error;

    config._retried = true;
    let accessToken;
    try {
      if (!tokenStore.refresh) throw error;
      ({ accessToken } = await refreshTokens(tokenStore.refresh));
    } catch {
      onAuthFailure();
      throw error;
    }
    config.headers.Authorization = `Bearer ${accessToken}`;
    return api(config);
  },
);

export default api;
