import { MapPin } from "lucide-react";
import StatusBadge from "../StatusBadge";

export default function ClaimSummary({ title, description, location, status, category, author, createdAt }) {
  return (
    <>
      <header className="cf-claim-top">
        <div className="cf-claim-person">
          {author && <span className="cf-avatar" aria-hidden="true">{author[0]?.toUpperCase()}</span>}
          <div>
            {author && <p className="font-bold">{author}</p>}
            <div className="cf-claim-meta">
              {createdAt && (
                <time dateTime={createdAt}>
                  {new Date(createdAt).toLocaleDateString("es-AR", { day: "numeric", month: "short" })}
                </time>
              )}
              <span>{category}</span>
            </div>
          </div>
        </div>
        <StatusBadge status={status} />
      </header>
      <div className="cf-claim-body">
        <h3>{title}</h3>
        <p>{description}</p>
        {location && <div className="cf-claim-meta"><MapPin size={15} aria-hidden="true" /> {location}</div>}
      </div>
    </>
  );
}
