import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { PageFrame } from "./PageFrame";
import { Toast } from "../components/Toast";
import { useAuth } from "../contexts/AuthContext";
import { useTheme } from "../contexts/ThemeContext";
import { changePassword } from "../services/auth";
import { getErrorMessage } from "../utils/errors";

export function SettingsPage() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const { theme, setTheme } = useTheme();
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [saving, setSaving] = useState(false);
  const [toast, setToast] = useState<{
    message: string;
    type: "success" | "error";
  } | null>(null);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    if (newPassword.length < 12) {
      setToast({
        message: "Use at least 12 characters for the new password.",
        type: "error",
      });
      return;
    }
    if (
      !/[a-z]/.test(newPassword) ||
      !/[A-Z]/.test(newPassword) ||
      !/\d/.test(newPassword) ||
      !/[^A-Za-z0-9]/.test(newPassword)
    ) {
      setToast({
        message: "Include lowercase, uppercase, a number, and a symbol.",
        type: "error",
      });
      return;
    }
    if (newPassword !== confirmPassword) {
      setToast({
        message: "The new password entries do not match.",
        type: "error",
      });
      return;
    }
    setSaving(true);
    try {
      await changePassword(currentPassword, newPassword);
      setCurrentPassword("");
      setNewPassword("");
      setConfirmPassword("");
      await logout();
      navigate("/login", {
        replace: true,
        state: { message: "Password changed. Sign in with your new password." },
      });
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Unable to change password."),
        type: "error",
      });
    } finally {
      setSaving(false);
    }
  };

  return (
    <PageFrame
      eyebrow="PREFERENCES"
      title="Settings"
      description="Manage your appearance and account credentials."
    >
      <div className="settings-layout">
        <section className="table-card settings-card">
          <div className="table-card-header">
            <div>
              <h2>Appearance</h2>
              <p>Choose how PeopleDesk looks on this device.</p>
            </div>
          </div>
          <div className="settings-content">
            <label className="settings-select-label">
              Theme
              <select
                value={theme}
                onChange={(event) =>
                  setTheme(event.target.value as typeof theme)
                }
              >
                <option value="light">Light</option>
                <option value="dark">Dark</option>
                <option value="midnight">Midnight</option>
                <option value="forest">Forest</option>
                <option value="system">System default</option>
              </select>
            </label>
            <p className="settings-help">
              Your selection is saved locally. System default follows your
              operating system appearance.
            </p>
          </div>
        </section>
        <section className="table-card settings-card">
          <div className="table-card-header">
            <div>
              <h2>Account</h2>
              <p>Account information and password management.</p>
            </div>
          </div>
          <div className="settings-account-info">
            <span>Email</span>
            <strong>{user?.email}</strong>
            <span>Role</span>
            <strong>{user?.role}</strong>
            <span>Status</span>
            <strong>{user?.enabled ? "Active" : "Disabled"}</strong>
            <span>Email verification</span>
            <strong>{user?.emailVerified ? "Verified" : "Pending"}</strong>
            <span>Mobile verification</span>
            <strong>{user?.mobileVerified ? "Verified" : "Pending"}</strong>
          </div>
          <form
            className="employee-form password-form"
            onSubmit={(event) => void submit(event)}
          >
            <h3>Change password</h3>
            <label>
              Current password{" "}
              <span className="required-mark" aria-hidden="true">
                *
              </span>
              <input
                required
                autoComplete="current-password"
                type="password"
                value={currentPassword}
                onChange={(event) => setCurrentPassword(event.target.value)}
              />
            </label>
            <label>
              New password{" "}
              <span className="required-mark" aria-hidden="true">
                *
              </span>
              <input
                required
                minLength={12}
                autoComplete="new-password"
                type="password"
                value={newPassword}
                onChange={(event) => setNewPassword(event.target.value)}
              />
              <small>Use at least 12 characters.</small>
            </label>
            <label>
              Confirm new password{" "}
              <span className="required-mark" aria-hidden="true">
                *
              </span>
              <input
                required
                minLength={12}
                autoComplete="new-password"
                type="password"
                value={confirmPassword}
                onChange={(event) => setConfirmPassword(event.target.value)}
              />
            </label>
            <button className="button button-primary" disabled={saving}>
              {saving ? "Updating…" : "Update password"}
            </button>
          </form>
        </section>
      </div>
      {toast && <Toast {...toast} onClose={() => setToast(null)} />}
    </PageFrame>
  );
}
