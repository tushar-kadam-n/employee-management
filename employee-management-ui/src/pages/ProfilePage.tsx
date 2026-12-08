import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import { PageFrame } from "./PageFrame";
import { Icon } from "../components/Icon";
import { useAuth } from "../contexts/AuthContext";
import {
  confirmMobileVerification,
  getCurrentUser,
  getProfileImage,
  removeProfileImage,
  requestMobileVerification,
  updateProfile,
  uploadProfileImage,
} from "../services/auth";
import { getErrorMessage } from "../utils/errors";
import { Toast } from "../components/Toast";
import { VerificationBadge } from "../components/VerificationBadge";
import type { CurrentUser } from "../types/auth";

export function ProfilePage() {
  const { user, updateUser } = useAuth();
  const [profile, setProfile] = useState<CurrentUser | null>(user);
  const [fullName, setFullName] = useState(user?.fullName ?? "");
  const [phoneNumber, setPhoneNumber] = useState(user?.phoneNumber ?? "");
  const [address, setAddress] = useState(user?.address ?? "");
  const [imageUrl, setImageUrl] = useState<string | null>(null);
  const [imageFile, setImageFile] = useState<File | null>(null);
  const [otp, setOtp] = useState("");
  const [otpRequested, setOtpRequested] = useState(false);
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState("");
  const [toast, setToast] = useState<{
    message: string;
    type: "success" | "error";
  } | null>(null);

  useEffect(() => {
    getCurrentUser()
      .then((next) => {
        setProfile(next);
        setFullName(next.fullName);
        setPhoneNumber(next.phoneNumber ?? "");
        setAddress(next.address ?? "");
        updateUser(next);
      })
      .catch((reason) =>
        setError(getErrorMessage(reason, "Unable to load your profile.")),
      )
      .finally(() => setLoading(false));
  }, [updateUser]);

  useEffect(() => {
    let active = true;
    let objectUrl: string | null = null;
    if (user?.profileImageUrl)
      getProfileImage()
        .then((blob) => {
          if (active) {
            objectUrl = URL.createObjectURL(blob);
            setImageUrl(objectUrl);
          }
        })
        .catch(() => undefined);
    return () => {
      active = false;
      if (objectUrl) URL.revokeObjectURL(objectUrl);
    };
  }, [user?.profileImageUrl]);

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true);
    try {
      const updated = await updateProfile({
        fullName,
        phoneNumber: profile?.phoneNumber ?? null,
        address: address || null,
      });
      setProfile(updated);
      updateUser(updated);
      setToast({ message: "Profile updated.", type: "success" });
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Unable to update your profile."),
        type: "error",
      });
    } finally {
      setSaving(false);
    }
  };

  const fields: [string, ReactNode][] = [
    ["First name", profile?.firstName ?? "—"],
    ["Last name", profile?.lastName ?? "—"],
    ["Date of birth", profile?.dateOfBirth ?? "—"],
    ["Gender", profile?.gender ?? "—"],
    [
      "Employee ID",
      profile?.employeeId ? String(profile.employeeId) : "Not linked",
    ],
    ["Department", profile?.department ?? "Not assigned"],
    ["Designation", profile?.designation ?? "Not assigned"],
    ["Date of joining", profile?.dateOfJoining ?? "—"],
    ["Reporting manager", profile?.reportingManagerName ?? "Not assigned"],
    ["Role", profile?.role ?? "—"],
    ["Account status", profile?.enabled ? "Active" : "Disabled"],
    ["Email", <VerificationBadge channel="Email" verified={Boolean(profile?.emailVerified)} />],
    ["Mobile", <VerificationBadge channel="Mobile" verified={Boolean(profile?.mobileVerified)} />],
    [
      "Last login",
      profile?.lastLoginAt
        ? new Date(profile.lastLoginAt).toLocaleString()
        : "Never",
    ],
  ];

  const uploadImage = async () => {
    if (!imageFile) return;
    try {
      await uploadProfileImage(imageFile);
      setImageFile(null);
      const blob = await getProfileImage();
      setImageUrl(URL.createObjectURL(blob));
      const next = await getCurrentUser();
      setProfile(next);
      updateUser(next);
      setToast({ message: "Profile image updated.", type: "success" });
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Unable to upload the image."),
        type: "error",
      });
    }
  };
  const deleteImage = async () => {
    try {
      await removeProfileImage();
      setImageUrl(null);
      const next = await getCurrentUser();
      setProfile(next);
      updateUser(next);
      setToast({ message: "Profile image removed.", type: "success" });
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Unable to remove the image."),
        type: "error",
      });
    }
  };
  const sendOtp = async () => {
    try {
      await requestMobileVerification(phoneNumber);
      setOtpRequested(true);
      setToast({
        message: "Verification code sent. Check the configured SMS channel.",
        type: "success",
      });
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Unable to send a verification code."),
        type: "error",
      });
    }
  };
  const verifyOtp = async () => {
    try {
      await confirmMobileVerification(otp);
      const next = await getCurrentUser();
      setProfile(next);
      updateUser(next);
      setOtp("");
      setOtpRequested(false);
      setToast({ message: "Mobile number verified.", type: "success" });
    } catch (reason) {
      setToast({
        message: getErrorMessage(reason, "Verification failed."),
        type: "error",
      });
    }
  };

  return (
    <PageFrame
      eyebrow="ACCOUNT"
      title="My Profile"
      description="Review your account and update your contact information."
    >
      {loading ? (
        <section className="table-card">
          <div className="state-panel">
            <div className="spinner" />
            <p>Loading profile…</p>
          </div>
        </section>
      ) : error ? (
        <section className="table-card">
          <div className="state-panel error-panel">{error}</div>
        </section>
      ) : (
        profile && (
          <div className="profile-layout">
            <section className="table-card profile-card">
              <div className="profile-identity">
                {imageUrl ? (
                  <img
                    className="profile-avatar-image"
                    src={imageUrl}
                    alt="Profile"
                  />
                ) : (
                  <span className="profile-avatar">
                    <Icon name="user" />
                  </span>
                )}
                <div>
                  <h2>{profile.fullName}</h2>
                  <p>{profile.email}</p>
                </div>
                <span
                  className={`status-pill ${profile.enabled ? "status-active" : "status-inactive"}`}
                >
                  {profile.enabled ? "Active" : "Disabled"}
                </span>
              </div>
              <div className="profile-image-controls">
                <label>
                  Profile image
                  <input
                    type="file"
                    accept="image/jpeg,image/png,image/webp"
                    onChange={(event) => {
                      const file = event.target.files?.[0] ?? null;
                      if (file && file.size > 5 * 1024 * 1024) {
                        setToast({
                          message: "Image must be 5 MB or smaller.",
                          type: "error",
                        });
                        return;
                      }
                      setImageFile(file);
                      if (file) {
                        const next = URL.createObjectURL(file);
                        setImageUrl(next);
                      }
                    }}
                  />
                </label>
                {imageFile && (
                  <button
                    type="button"
                    className="button button-primary"
                    onClick={() => void uploadImage()}
                  >
                    Save image
                  </button>
                )}
                {profile.profileImageUrl && (
                  <button
                    type="button"
                    className="button button-secondary"
                    onClick={() => void deleteImage()}
                  >
                    Remove image
                  </button>
                )}
              </div>
              <dl className="profile-details">
                {fields.map(([label, value]) => (
                  <div key={label}>
                    <dt>{label}</dt>
                    <dd>{value}</dd>
                  </div>
                ))}
              </dl>
            </section>
            <section className="table-card profile-edit-card">
              <div className="table-card-header">
                <div>
                  <h2>Contact details</h2>
                  <p>
                    Role, email, and employment status are managed by an
                    administrator.
                  </p>
                </div>
              </div>
              <form
                className="employee-form profile-form"
                onSubmit={(event) => void submit(event)}
              >
                <label>
                  Full name{" "}
                  <span className="required-mark" aria-hidden="true">
                    *
                  </span>
                  <input
                    required
                    maxLength={150}
                    value={fullName}
                    onChange={(event) => setFullName(event.target.value)}
                  />
                </label>
                <label>
                  Email
                  <input type="email" value={profile.email} disabled />
                </label>
                <label>
                  Phone number
                  <input
                    maxLength={40}
                    value={phoneNumber}
                    onChange={(event) => setPhoneNumber(event.target.value)}
                  />
                </label>
                {(!profile.mobileVerified ||
                  phoneNumber !== (profile.phoneNumber ?? "")) && (
                  <div className="verification-actions">
                    <p className="form-intro">
                      A changed number is saved only after its OTP is verified.
                      Your current verified number remains active until then.
                    </p>
                    <button
                      type="button"
                      className="button button-secondary"
                      disabled={!phoneNumber.trim()}
                      onClick={() => void sendOtp()}
                    >
                      Send mobile code
                    </button>
                    {otpRequested && (
                      <>
                        <label>
                          Verification code
                          <input
                            inputMode="numeric"
                            maxLength={6}
                            value={otp}
                            onChange={(event) => setOtp(event.target.value)}
                          />
                        </label>
                        <button
                          type="button"
                          className="button button-secondary"
                          onClick={() => void verifyOtp()}
                        >
                          Verify mobile
                        </button>
                      </>
                    )}
                  </div>
                )}
                <label>
                  Address
                  <textarea
                    rows={3}
                    maxLength={2000}
                    value={address}
                    onChange={(event) => setAddress(event.target.value)}
                  />
                </label>
                <button className="button button-primary" disabled={saving}>
                  {saving ? "Saving…" : "Save profile"}
                </button>
              </form>
            </section>
          </div>
        )
      )}
      {toast && <Toast {...toast} onClose={() => setToast(null)} />}
    </PageFrame>
  );
}
