import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../contexts/AuthContext";
import { getErrorMessage } from "../utils/errors";
import { EmailField } from "../components/EmailField";
import { Icon } from "../components/Icon";
import { emailValidationError } from "../utils/email";

export function LoginPage() {
  const { login, loading } = useAuth();
  const location = useLocation();
  const navigate = useNavigate();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [submitted, setSubmitted] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const successMessage = (location.state as { message?: string } | null)
    ?.message;

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setSubmitted(true);
    setError("");
    if (emailValidationError(email, true, 190) || !password) {
      if (!password) setError("Password is required.");
      return;
    }
    try {
      await login(email.trim().toLowerCase(), password);
      const destination = (location.state as { from?: string } | null)?.from;
      // The server remains the authority for permissions; role routing only selects a useful landing page.
      navigate(destination && destination !== "/login" ? destination : "/", {
        replace: true,
      });
    } catch (reason) {
      setError(
        getErrorMessage(
          reason,
          "Unable to sign in. Check your email and password.",
        ),
      );
    }
  };

  return (
    <main className="login-screen login-screen-redesigned">
      <div className="login-layout">
        <aside className="login-intro-panel">
          <Link
            className="login-brand"
            to="/login"
            aria-label="PeopleDesk home"
          >
            <span className="brand-mark">P</span>
            <span>
              People<span className="brand-light">desk</span>
            </span>
          </Link>
          <div className="login-intro-copy">
            <p className="eyebrow">EMPLOYEE EXPERIENCE PLATFORM</p>
            <h2>
              People operations,
              <br />
              made clear.
            </h2>
            <p>
              Access the tools and information you need to support your workday.
            </p>
          </div>
          <p className="login-intro-footer">
            A secure workspace for your organization
          </p>
        </aside>
        <section
          className="login-card login-panel"
          aria-labelledby="login-heading"
        >
          <div className="login-panel-heading">
            <p className="eyebrow">YOUR WORKSPACE</p>
            <h1 id="login-heading">Welcome back</h1>
            <p className="login-subtitle">
              Sign in with your organization account to continue.
            </p>
          </div>
          <form
            className="login-form"
            noValidate
            onSubmit={(event) => void submit(event)}
          >
            <EmailField
              label="Email"
              autoComplete="username"
              maxLength={190}
              required
              submitted={submitted}
              value={email}
              onChange={(value) => {
                setEmail(value);
                setError("");
              }}
            />
            <label>
              Password{" "}
              <span className="required-mark" aria-hidden="true">
                *
              </span>
              <div className="login-password-field">
                <input
                  autoComplete="current-password"
                  type={showPassword ? "text" : "password"}
                  required
                  value={password}
                  aria-label="Password"
                  aria-invalid={submitted && !password}
                  aria-describedby={submitted && !password ? "login-error" : undefined}
                  onChange={(event) => {
                    setPassword(event.target.value);
                    setError("");
                  }}
                />
                <button
                  type="button"
                  className="login-password-toggle"
                  aria-label={showPassword ? "Hide password" : "Show password"}
                  aria-pressed={showPassword}
                  onClick={() => setShowPassword((visible) => !visible)}
                >
                  <Icon name="eye" />
                  <span>{showPassword ? "Hide" : "Show"}</span>
                </button>
              </div>
            </label>
            <div className="login-forgot-row">
              <Link to="/forgot-password">Forgot password?</Link>
            </div>
            {error && (
              <p id="login-error" role="alert" className="login-error">
                {error}
              </p>
            )}
            {successMessage && (
              <p role="status" className="success-message">
                {successMessage}
              </p>
            )}
            <button className="button button-primary" disabled={loading}>
              {loading ? "Signing in…" : "Sign in"}
            </button>
          </form>
          <div className="login-links">
            <span>Having trouble signing in?</span>
            <Link to="/verify-email">Resend verification email</Link>
          </div>
        </section>
      </div>
    </main>
  );
}
