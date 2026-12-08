import { createContext, useCallback, useContext, useRef, useState, type ReactNode } from "react";
import { Modal } from "../components/Modal";

export type ConfirmationOptions = {
  title: string;
  message: string;
  confirmLabel?: string;
  destructive?: boolean;
};
type ConfirmationContextValue = { confirm: (options: ConfirmationOptions) => Promise<boolean> };
const ConfirmationContext = createContext<ConfirmationContextValue | null>(null);

export function ConfirmationProvider({ children }: { children: ReactNode }) {
  const [pending, setPending] = useState<ConfirmationOptions | null>(null);
  const resolveRef = useRef<((confirmed: boolean) => void) | null>(null);

  const finish = useCallback((confirmed: boolean) => {
    resolveRef.current?.(confirmed);
    resolveRef.current = null;
    setPending(null);
  }, []);
  const confirm = useCallback((options: ConfirmationOptions) => new Promise<boolean>((resolve) => {
    resolveRef.current?.(false);
    resolveRef.current = resolve;
    setPending(options);
  }), []);

  return (
    <ConfirmationContext.Provider value={{ confirm }}>
      {children}
      {pending && (
        <Modal title={pending.title} onClose={() => finish(false)}>
          <div className="confirmation-content">
            <p>{pending.message}</p>
            <div className="form-actions">
              <button type="button" className="button button-secondary" onClick={() => finish(false)}>Cancel</button>
              <button type="button" autoFocus className={`button ${pending.destructive ? "button-danger" : "button-primary"}`} onClick={() => finish(true)}>
                {pending.confirmLabel ?? "Continue"}
              </button>
            </div>
          </div>
        </Modal>
      )}
    </ConfirmationContext.Provider>
  );
}

export function useConfirmation() {
  const context = useContext(ConfirmationContext);
  if (!context) throw new Error("useConfirmation must be used inside ConfirmationProvider");
  return context.confirm;
}
