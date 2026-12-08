import axios from "axios";

type ApiErrorBody = {
  message?: unknown;
  field?: unknown;
  errors?: Record<string, unknown>;
};

const statusMessages: Record<number, string> = {
  400: "Check the entered information and try again.",
  401: "Your session has expired or the sign-in details are invalid.",
  403: "You do not have permission to perform this action.",
  404: "The requested information could not be found.",
  409: "This change conflicts with existing information.",
  422: "Some entered information could not be accepted.",
  500: "The server could not complete the request. Please try again.",
};

function responseBody(error: unknown): ApiErrorBody | undefined {
  return axios.isAxiosError<ApiErrorBody>(error) && error.response?.data
    ? error.response.data
    : undefined;
}

export function getErrorMessage(error: unknown, fallback: string): string {
  if (axios.isAxiosError(error)) {
    const body = responseBody(error);
    const message = body?.message;
    if (typeof message === "string" && message.trim()) return message.trim();
    if (!error.response) return "The server is unavailable. Check your connection and try again.";
    return statusMessages[error.response.status] ?? fallback;
  }
  return fallback;
}

export function getFieldErrors(error: unknown): Record<string, string> {
  const body = responseBody(error);
  if (!body) return {};
  const result: Record<string, string> = {};
  if (body.errors && typeof body.errors === "object") {
    for (const [field, value] of Object.entries(body.errors)) {
      if (typeof value === "string" && value.trim()) result[field] = value.trim();
    }
  }
  if (typeof body.field === "string" && typeof body.message === "string" && body.field && !result[body.field]) {
    result[body.field] = body.message;
  }
  return result;
}
