import { Inbox } from "lucide-react";

export default function EmptyState({ icon: Icon = Inbox, title, description, action }) {
  return (
    <div className="cf-empty">
      <span className="cf-section-icon">
        {typeof Icon === "string" ? <Inbox size={22} aria-hidden="true" /> : <Icon size={22} aria-hidden="true" />}
      </span>
      <h3>{title}</h3>
      {description && <p>{description}</p>}
      {action}
    </div>
  );
}
