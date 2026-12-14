import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  requestEmailVerification,
  requestPasswordReset,
  resetPassword,
  setupAccount,
  verifyEmail,
} from "../services/auth";
import { getErrorMessage } from "../utils/errors";
import { EmailField } from "../components/EmailField";
import { VerificationBadge } from "../components/VerificationBadge";
import { emailValidationError } from "../utils/email";

function AuthCard({ title, children }: { title: string; children: ReactNode }) {
  return (
    <main className="login-screen">
      <section className="login-card">
        <div className="login-brand">
          <span className="brand-mark">P</span>
          <span>
            People<span className="brand-light">desk</span>
          </span>
        </div>
        <p className="eyebrow">ACCOUNT SECURITY</p>
        <h1>{title}</h1>
        {children}
        <p className="login-subtitle">
          <Link to="/login">Return to sign in</Link>
        </p>
      </section>
    </main>
  );
}

export function ForgotPasswordPage() {
  const [email, setEmail] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  async function submit(event: FormEvent) {
    event.preventDefault();
    setSubmitted(true);
    setError("");
    setMessage("");
    if (emailValidationError(email, true, 190)) return;
    setBusy(true);
    try {
      setMessage(await requestPasswordReset(email.trim().toLowerCase()));
    } catch (reason) {
      setError(getErrorMessage(reason, "Unable to request a password reset."));
    } finally {
      setBusy(false);
    }
  }
  return (
    <AuthCard title="Forgot password">
      <p className="login-subtitle">
        Enter your account email. If it is registered, we’ll send a reset link.
      </p>
      <form
        className="login-form"
        noValidate
        onSubmit={(event) => void submit(event)}
      >
        <EmailField
          maxLength={190}
          required
          submitted={submitted}
          value={email}
          onChange={setEmail}
        />
        {message && (
          <p role="status" className="success-message">
            {message}
          </p>
        )}
        {error && (
          <p role="alert" className="login-error">
            {error}
          </p>
        )}
        <button className="button button-primary" disabled={busy}>
          {busy ? "Sending…" : "Send reset link"}
        </button>
      </form>
    </AuthCard>
  );
}

export function ResetPasswordPage() {
  const [params] = useSearchParams();
  const token = params.get("token") ?? "";
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  async function submit(event: FormEvent) {
    event.preventDefault();
    setError("");
    setMessage("");
    if (password !== confirm) {
      setError("Passwords do not match.");
      return;
    }
    setBusy(true);
    try {
      setMessage(await resetPassword(token, password));
    } catch (reason) {
      setError(
        getErrorMessage(reason, "This reset link is invalid or expired."),
      );
    } finally {
      setBusy(false);
    }
  }
  return (
    <AuthCard title="Reset password">
      <p className="login-subtitle">
        Choose a strong password with at least 12 characters, upper and lower
        case, a number, and a symbol.
      </p>
      {!token ? (
        <p role="alert" className="login-error">
          The reset link does not contain a token.
        </p>
      ) : (
        <form className="login-form" onSubmit={(event) => void submit(event)}>
          <label>
            New password{" "}
            <span className="required-mark" aria-hidden="true">
              *
            </span>
            <input
              required
              minLength={12}
              maxLength={72}
              type="password"
              autoComplete="new-password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
            />
          </label>
          <label>
            Confirm password{" "}
            <span className="required-mark" aria-hidden="true">
              *
            </span>
            <input
              required
              minLength={12}
              maxLength={72}
              type="password"
              autoComplete="new-password"
              value={confirm}
              onChange={(event) => setConfirm(event.target.value)}
            />
          </label>
          {message && (
            <p role="status" className="success-message">
              {message}
            </p>
          )}
          {error && (
            <p role="alert" className="login-error">
              {error}
            </p>
          )}
          <button className="button button-primary" disabled={busy}>
            {busy ? "Saving…" : "Set new password"}
          </button>
        </form>
      )}
    </AuthCard>
  );
}

export function SetupAccountPage() {
  const [params] = useSearchParams();
  const token = params.get("token") ?? "";
  const [password, setPassword] = useState("");
  const [confirm, setConfirm] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  const passwordIsStrong = password.length >= 12 && password.length <= 72 && /[a-z]/.test(password) && /[A-Z]/.test(password) && /\d/.test(password) && /[^A-Za-z0-9]/.test(password);
  const passwordError = submitted && !passwordIsStrong ? "Use 12–72 characters with lowercase, uppercase, a number, and a symbol." : "";
  const confirmError = submitted && password !== confirm ? "Passwords do not match." : "";
  async function submit(event: FormEvent) {
    event.preventDefault();
    setSubmitted(true);
    setError("");
    setMessage("");
    if (!passwordIsStrong || password !== confirm) return;
    setBusy(true);
    try {
      setMessage(await setupAccount(token, password));
    } catch (reason) {
      setError(
        getErrorMessage(reason, "This setup link is invalid or expired."),
      );
    } finally {
      setBusy(false);
    }
  }
  return (
    <AuthCard title="Set up your account">
      <p className="login-subtitle">
        Choose a password with at least 12 characters, upper and lower case, a
        number, and a symbol.
      </p>
      {!token ? (
        <p role="alert" className="login-error">
          The setup link does not contain a token.
        </p>
      ) : (
        <form className="login-form" noValidate onSubmit={(event) => void submit(event)}>
          <label>
            New password{" "}
            <span className="required-mark" aria-hidden="true">
              *
            </span>
            <input
              required
              minLength={12}
              maxLength={72}
              type="password"
              autoComplete="new-password"
              value={password}
              aria-invalid={Boolean(passwordError)}
              aria-describedby={passwordError ? "setup-password-error" : undefined}
              onChange={(event) => { setPassword(event.target.value); setError(""); }}
            />
            {passwordError && <small className="field-error" id="setup-password-error">{passwordError}</small>}
          </label>
          <label>
            Confirm password{" "}
            <span className="required-mark" aria-hidden="true">
              *
            </span>
            <input
              required
              minLength={12}
              maxLength={72}
              type="password"
              autoComplete="new-password"
              value={confirm}
              aria-invalid={Boolean(confirmError)}
              aria-describedby={confirmError ? "setup-confirm-error" : undefined}
              onChange={(event) => { setConfirm(event.target.value); setError(""); }}
            />
            {confirmError && <small className="field-error" id="setup-confirm-error">{confirmError}</small>}
          </label>
          {message && (
            <p role="status" className="success-message">
              {message}
            </p>
          )}
          {error && (
            <p role="alert" className="login-error">
              {error}
            </p>
          )}
          <button className="button button-primary" disabled={busy}>
            {busy ? "Activating…" : "Activate account"}
          </button>
        </form>
      )}
    </AuthCard>
  );
}

export function VerifyEmailPage() {
  const [params] = useSearchParams();
  const token = params.get("token") ?? "";
  const [email, setEmail] = useState("");
  const [message, setMessage] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [submitted, setSubmitted] = useState(false);
  useEffect(() => {
    if (!token) return;
    let active = true;
    void verifyEmail(token)
      .then((value) => {
        if (active) setMessage(value);
      })
      .catch((reason) => {
        if (active)
          setError(
            getErrorMessage(
              reason,
              "This verification link is invalid or expired.",
            ),
          );
      });
    return () => {
      active = false;
    };
  }, [token]);
  async function resend(event: FormEvent) {
    event.preventDefault();
    setSubmitted(true);
    setError("");
    setMessage("");
    if (emailValidationError(email, true, 190)) return;
    setBusy(true);
    try {
      setMessage(await requestEmailVerification(email.trim().toLowerCase()));
    } catch (reason) {
      setError(
        getErrorMessage(reason, "Unable to request a verification link."),
      );
    } finally {
      setBusy(false);
    }
  }
  return (
    <AuthCard title="Email verification">
      {token ? (
        error ? (
          <p role="alert" className="login-error">{error}</p>
        ) : message ? (
          <div className="auth-verification-result" role="status">
            <VerificationBadge channel="Email" verified />
            <p className="success-message">{message}</p>
          </div>
        ) : (
          <p role="status" className="login-subtitle">Verifying your email…</p>
        )
      ) : (
        <>
          <p className="login-subtitle">
            Request a new verification link. The response is the same whether or
            not the account exists.
          </p>
          <form
            className="login-form"
            noValidate
            onSubmit={(event) => void resend(event)}
          >
            <EmailField
              maxLength={190}
              required
              submitted={submitted}
              value={email}
              onChange={setEmail}
            />
            {message && (
              <p role="status" className="success-message">
                {message}
              </p>
            )}
            {error && (
              <p role="alert" className="login-error">
                {error}
              </p>
            )}
            <button className="button button-primary" disabled={busy}>
              {busy ? "Sending…" : "Send verification link"}
            </button>
          </form>
        </>
      )}
    </AuthCard>
  );
}
