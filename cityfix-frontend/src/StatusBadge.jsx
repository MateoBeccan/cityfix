import { Check, Circle, CircleX, Clock3, RefreshCw } from "lucide-react";

const states = {
  pendiente: ["pending", Clock3],
  "en proceso": ["progress", RefreshCw],
  resuelto: ["resolved", Check],
  rechazado: ["rejected", CircleX],
};

export default function StatusBadge({ status, size = "md" }) {
  const key = status?.trim().toLowerCase();
  const [tone, Icon] = Object.hasOwn(states, key) ? states[key] : ["unknown", Circle];
  return (
    <span className={`cf-status cf-status--${size}`} data-status={tone}>
      <Icon size={13} strokeWidth={2.3} aria-hidden="true" />
      {status || "Sin estado"}
    </span>
  );
}
