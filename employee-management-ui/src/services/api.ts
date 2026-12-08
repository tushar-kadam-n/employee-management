import axios from "axios";
import type { LoginResponse } from "../types/auth";

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || "http://localhost:8080",
  withCredentials: true,
});

let accessToken: string | null = null;
let refreshInFlight: Promise<LoginResponse> | null = null;

declare module "axios" {
  export interface AxiosRequestConfig {
    _emsRetried?: boolean;
  }
}

export function setAccessToken(token: string | null) {
  accessToken = token;
}

function refreshAccessToken(): Promise<LoginResponse> {
  if (!refreshInFlight) {
    refreshInFlight = api
      .post<LoginResponse>("/auth/refresh", {})
      .then((response) => {
        setAccessToken(response.data.accessToken);
        return response.data;
      })
      .finally(() => {
        refreshInFlight = null;
      });
  }
  return refreshInFlight;
}

api.interceptors.request.use((config) => {
  const url = String(config.url ?? "");
  const publicAuthRequest = [
    "/auth/login",
    "/auth/refresh",
    "/auth/forgot-password",
    "/auth/reset-password",
    "/auth/verify-email",
    "/auth/verification/request",
  ].some((path) => url.includes(path));
  if (accessToken && !publicAuthRequest)
    config.headers.Authorization = `Bearer ${accessToken}`;
  else delete config.headers.Authorization;
  return config;
});

api.interceptors.response.use(
  (response) => response,
  async (error) => {
    const config = error.config;
    const url = String(config?.url ?? "");
    if (
      error.response?.status === 401 &&
      config &&
      !config._emsRetried &&
      ![
        "/auth/login",
        "/auth/refresh",
        "/auth/forgot-password",
        "/auth/reset-password",
        "/auth/verify-email",
        "/auth/verification/request",
      ].some((path) => url.includes(path))
    ) {
      config._emsRetried = true;
      try {
        const refreshed = await refreshAccessToken();
        window.dispatchEvent(
          new CustomEvent("ems:session-restored", { detail: refreshed.user }),
        );
        config.headers.Authorization = `Bearer ${refreshed.accessToken}`;
        return api(config);
      } catch {
        setAccessToken(null);
        window.dispatchEvent(new Event("ems:unauthorized"));
      }
    }
    return Promise.reject(error);
  },
);
