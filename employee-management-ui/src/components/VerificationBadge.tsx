import { Icon } from "./Icon";

interface VerificationBadgeProps {
  channel: "Email" | "Mobile";
  verified: boolean;
}

export function VerificationBadge({ channel, verified }: VerificationBadgeProps) {
  return (
    <span
      className={`verification-badge ${verified ? "is-verified" : "is-pending"}`}
    >
      <Icon name={verified ? "check" : "alert"} />
      <span>{channel} {verified ? "Verified" : "Pending"}</span>
    </span>
  );
}
