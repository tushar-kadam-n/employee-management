import { useEffect } from "react";
import { Icon } from "./Icon";

export function Toast({
  message,
  type,
  onClose,
}: {
  message: string;
  type: "success" | "error";
  onClose: () => void;
}) {
  useEffect(() => {
    const timer = window.setTimeout(onClose, 4500);
    return () => window.clearTimeout(timer);
  }, [message, onClose]);
  return (
    <div
      className={`toast toast-${type}`}
      role={type === "error" ? "alert" : "status"}
      aria-live={type === "error" ? "assertive" : "polite"}
    >
      <span className="toast-icon">
        <Icon name={type === "success" ? "check" : "alert"} />
      </span>
      <span>{message}</span>
      <button type="button" aria-label="Dismiss notification" onClick={onClose}>
        <Icon name="close" />
      </button>
    </div>
  );
}
