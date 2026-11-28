# Authentication and account configuration

The backend uses the `dev` profile for local development. It writes account emails and SMS codes to backend logs so the flows can be exercised without an external provider. The dev JWT signing value is only for a local machine; never reuse it in shared or deployed environments.

## Production environment

Set these variables before starting the backend. Generate the signing key locally with `openssl rand -base64 32`; never paste the generated key into a tracked file.

| Variable | Purpose |
| --- | --- |
| `EMS_JWT_SECRET` | Base64 secret decoding to at least 32 bytes; required for JWT signing in all profiles. |
| `EMS_COOKIE_SECURE` | Keep `true` for HTTPS deployments; set `false` only for local HTTP development. |
| `EMS_FRONTEND_URL` | Public frontend origin used to create email links. |
| `EMS_SMTP_HOST`, `EMS_SMTP_PORT` | SMTP server (port defaults to 25). |
| `EMS_SMTP_USERNAME`, `EMS_SMTP_PASSWORD` | SMTP credentials when authentication is enabled. |
| `EMS_SMTP_AUTH`, `EMS_SMTP_STARTTLS` | SMTP authentication and STARTTLS switches. |
| `EMS_MAIL_FROM`, `EMS_MAIL_FROM_NAME` | Verified sender address and display name. |
| `EMS_SMS_WEBHOOK_URL` | HTTPS endpoint for the SMS gateway adapter. It receives JSON `{ "to", "message", "sender?" }`. |
| `EMS_SMS_WEBHOOK_TOKEN` | Optional bearer token for the SMS gateway endpoint. |
| `EMS_SMS_SENDER_ID` | Optional sender ID included in the webhook payload. |
| `EMS_EMAIL_VERIFICATION_TTL` | Email verification lifetime in seconds (default 86400). |
| `EMS_PASSWORD_RESET_TTL` | Password reset lifetime in seconds (default 1800). |
| `EMS_ACCOUNT_SETUP_TTL` | Invitation/setup lifetime in seconds (default 604800). |
| `EMS_EMAIL_ACTION_COOLDOWN` | Email action resend cooldown in seconds (default 60). |
| `EMS_MOBILE_OTP_TTL` | Mobile OTP lifetime in seconds (default 300). |
| `EMS_MOBILE_OTP_COOLDOWN` | OTP resend cooldown in seconds (default 60). |
| `EMS_PROFILE_IMAGE_DIR` | Local profile image directory (default `./uploads/profile-images`). |
| `EMS_PROFILE_IMAGE_MAX_BYTES` | Profile image size limit (default 5242880). |
| `EMS_DEV_DEMO_PASSWORD` | Local-only password (12–72 characters). Used to add missing Admin/HR accounts and, only with both reset opt-ins below, to reset existing employee accounts. |
| `EMS_DEV_RESET_TEST_PASSWORDS` | Must be explicitly set to `true` for the one-shot employee password reset. |

Outside `dev`/`test`, email uses SMTP and SMS uses the configured webhook adapter. The SMS adapter is a provider boundary: connect it to the selected vendor's gateway, and provide credentials only through `EMS_SMS_WEBHOOK_TOKEN` or the gateway's own secret manager. The backend does not assume any vendor-specific payload beyond the documented adapter payload.

## Local flows

Start the backend with `SPRING_PROFILES_ACTIVE=dev` and set `EMS_JWT_SECRET` to a locally generated value. The dev initializer provisions one account for every employee using that employee's registered email, links it to the existing employee row, and leaves employee business data unchanged. Existing linked accounts keep their role and password hash; legacy linked login emails are updated to the employee email and their active refresh sessions are revoked. New accounts get a random BCrypt-hashed bootstrap secret and a one-time setup link; the secret itself is never logged or stored in plaintext. New roles are `MANAGER` for employees with a manager designation or reporting employees, otherwise `EMPLOYEE`.

The development employee initializer provisions one account per employee, links it to the registered email, enables it, and marks email verification and setup complete without sending email or requiring OTP. Existing account IDs, password hashes, roles, and employee reporting relationships are preserved during ordinary startup. Newly provisioned accounts receive only a random BCrypt bootstrap hash until the explicit common-password reset is run.

The existing Admin and HR accounts are preserved. Set `EMS_DEV_DEMO_PASSWORD` if you want missing local Admin/HR accounts to be added; during ordinary startup it is not applied to employee accounts. The `/accounts` admin flow also sends individual setup links. Existing employee and business records are retained by the dev initializers; no reset/truncate operation is used.

To explicitly set the same development password on all 30 existing employee accounts, export `EMS_DEV_DEMO_PASSWORD` and `EMS_DEV_RESET_TEST_PASSWORDS=true`, then run the backend once with `SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run -- --ems.dev-reset-test-passwords=true`. Use `SERVER_PORT=0` if port 8080 is already in use. The environment opt-in and one-shot command-line flag are both required; the reset does not run during ordinary startup. This mode skips unrelated legacy data correction, provisions any missing employee accounts, completes their dev verification/setup state, then validates all 30 employee/account/email links before writing passwords. It uses the configured Spring Security `PasswordEncoder`, clears failed-login locks, invalidates access-token versions, and revokes active refresh sessions in one reset transaction. It aborts without changing passwords if an employee link/email is mismatched, an unsupported role exists, or the account count is not 30. Admin/HR accounts are not modified. Startup output reports counts or employee IDs with validation problems; it never prints the password or hashes.

## Account and phone changes

Mobile OTP requests save a pending number, without replacing the existing number or its verified flag. Successful OTP confirmation atomically promotes the pending number and syncs a linked employee. Profile edits cannot bypass this OTP flow. Email addresses remain administrator-managed and read-only in the profile UI; email replacement is not exposed to users.
