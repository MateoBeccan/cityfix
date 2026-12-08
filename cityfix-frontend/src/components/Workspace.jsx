import { LoaderCircle } from "lucide-react";

export function PageHeading({ title, description, action }) {
  return (
    <header className="cf-page-heading">
      <div>
        <h1>{title}</h1>
        {description && <p>{description}</p>}
      </div>
      {action}
    </header>
  );
}

export function LoadingState({ label = "Cargando…" }) {
  return (
    <div role="status" className="cf-loader">
      <LoaderCircle size={21} className="animate-spin" aria-hidden="true" />
      <span>{label}</span>
    </div>
  );
}

export function MetricStrip({ items, label = "Resumen" }) {
  return (
    <dl className="cf-metrics" aria-label={label}>
      {items.map(({ label: name, value }) => (
        <div key={name}>
          <dt>{name}</dt>
          <dd>{value}</dd>
        </div>
      ))}
    </dl>
  );
}
