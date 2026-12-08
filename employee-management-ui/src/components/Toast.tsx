import { useCallback, useEffect, useRef, useState, type ReactNode } from "react";
import { Icon } from "./Icon";

export type ToastType = "success" | "error" | "warning" | "info";
type Notification = { id: number; message: string; type: ToastType };
const notificationEvent = "ems:notification";
let nextId = 0;

function publish(type: ToastType, message: string) {
  const safeMessage = typeof message === "string" ? message.trim().slice(0, 500) : "";
  if (!safeMessage || typeof window === "undefined") return;
  window.dispatchEvent(new CustomEvent(notificationEvent, { detail: { type, message: safeMessage } }));
}

export const toast = {
  success: (message: string) => publish("success", message),
  error: (message: string) => publish("error", message),
  warning: (message: string) => publish("warning", message),
  info: (message: string) => publish("info", message),
};

function ToastCard({ notification, onClose }: { notification: Notification; onClose: () => void }) {
  const { type, message } = notification;
  const icon = type === "success" ? "check" : type === "info" ? "info" : "alert";
  useEffect(() => {
    const timer = window.setTimeout(onClose, type === "error" ? 8500 : 5000);
    return () => window.clearTimeout(timer);
  }, [onClose, type]);

  return (
    <div className={`toast toast-${type}`} role={type === "error" ? "alert" : "status"} aria-live={type === "error" ? "assertive" : "polite"} aria-atomic="true">
      <span className="toast-icon"><Icon name={icon} /></span>
      <span className="toast-message">{message}</span>
      <button type="button" aria-label="Dismiss notification" onClick={onClose}><Icon name="close" /></button>
    </div>
  );
}

export function NotificationProvider({ children }: { children: ReactNode }) {
  const [notifications, setNotifications] = useState<Notification[]>([]);
  const dismiss = useCallback((id: number) => {
    setNotifications((current) => current.filter((item) => item.id !== id));
  }, []);

  useEffect(() => {
    const receive = (event: Event) => {
      const detail = (event as CustomEvent<{ type?: ToastType; message?: string }>).detail;
      if (!detail || !detail.message || !detail.type) return;
      setNotifications((current) => {
        if (current.some((item) => item.type === detail.type && item.message === detail.message)) return current;
        return [...current, { id: ++nextId, type: detail.type!, message: detail.message! }].slice(-4);
      });
    };
    window.addEventListener(notificationEvent, receive);
    return () => window.removeEventListener(notificationEvent, receive);
  }, []);

  return (
    <>
      {children}
      <section className="toast-viewport" aria-label="Notifications">
        {notifications.map((notification) => <ToastCard key={notification.id} notification={notification} onClose={() => dismiss(notification.id)} />)}
      </section>
    </>
  );
}

// Compatibility bridge for existing pages while they migrate to the global toast API.
export function Toast({ message, type, onClose }: { message: string; type: "success" | "error"; onClose: () => void }) {
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;
  useEffect(() => {
    toast[type](message);
    const timer = window.setTimeout(() => onCloseRef.current(), 0);
    return () => window.clearTimeout(timer);
  }, [message, type]);
  return null;
}
