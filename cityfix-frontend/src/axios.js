import axios from "axios";

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080",
});

const publicAuth = (url) => url === "/api/auth/login" || url === "/api/auth/register";

api.interceptors.request.use((config) => {
  const token = localStorage.getItem("token");
  if (token && !publicAuth(config.url)) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    const token = localStorage.getItem("token");
    const status = error.response?.status;
    if (token && error.config?.headers?.Authorization === `Bearer ${token}`) {
      if (status === 401) {
        localStorage.removeItem("token");
        window.dispatchEvent(new Event("cityfix:session-change"));
      } else if (status === 403 && error.config?.url !== "/api/users/me") {
        window.dispatchEvent(new Event("cityfix:refresh-session"));
      }
    }
    return Promise.reject(error);
  },
);

export function apiErrorMessage(error, fallback) {
  return error.response?.data?.error || fallback;
}

export function isVersionConflict(error) {
  return error.response?.status === 409 && error.response?.data?.code === "CLAIM_VERSION_CONFLICT";
}

export default api;
