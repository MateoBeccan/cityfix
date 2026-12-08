import { useEffect, useState } from "react";
import { ArrowRight, CircleAlert, MapPin, Plus } from "lucide-react";
import { Link } from "react-router-dom";
import api from "./axios";
import Button from "./Button";
import EmptyState from "./EmptyState";
import StatusBadge from "./StatusBadge";
import { useAuth } from "./AuthContext";
import { LoadingState, MetricStrip, PageHeading } from "./components/Workspace";

export default function DashboardCitizen() {
  const { token, logout } = useAuth();
  const [claims, setClaims] = useState(null);
  const [error, setError] = useState(false);
  const [retry, setRetry] = useState(0);

  useEffect(() => {
    const request = new AbortController();
    api.get("/api/claims/my-claims", { signal: request.signal, headers: { Authorization: `Bearer ${token}` } })
      .then(({ data }) => setClaims(data))
      .catch((failure) => {
        if (request.signal.aborted) return;
        if ([401, 403].includes(failure.response?.status)) {
          logout("/login");
          return;
        }
        setError(true);
      });
    return () => request.abort();
  }, [token, logout, retry]);

  const newClaim = <Link to="/claims/new" className="cf-button"><Plus size={19} aria-hidden="true" /> Nuevo reclamo</Link>;
  const metrics = claims && [
    { label: "Reclamos registrados", value: claims.length },
    { label: "Pendientes", value: claims.filter((claim) => (claim.estado?.nombre || claim.estado) === "Pendiente").length },
    { label: "Resueltos", value: claims.filter((claim) => (claim.estado?.nombre || claim.estado) === "Resuelto").length },
  ];

  return (
    <>
      <PageHeading title="Panel ciudadano" description="Revisá el estado de tus reclamos o registrá un problema urbano." action={newClaim} />
      {metrics && <MetricStrip label="Resumen de mis reclamos" items={metrics} />}
      <section className="cf-panel" aria-labelledby="mis-reclamos">
        <div className="cf-panel-title">
          <h2 id="mis-reclamos">Actividad reciente</h2>
          {claims?.length > 0 && <Link to="/claims" className="cf-text-link">Ver mis reclamos <ArrowRight size={17} aria-hidden="true" /></Link>}
        </div>
        {error && (
          <EmptyState icon={CircleAlert} title="No pudimos cargar tus reclamos" action={<Button onClick={() => { setError(false); setRetry((value) => value + 1); }}>Reintentar</Button>} />
        )}
        {!error && !claims && <LoadingState label="Cargando tus reclamos…" />}
        {claims?.length === 0 && <EmptyState title="Todavía no tenés reclamos" description="Cuando registres un reclamo, vas a poder seguir su estado desde acá." action={newClaim} />}
        {claims?.length > 0 && (
          <ul className="cf-rows">
            {claims.slice(0, 5).map((claim) => (
              <li key={claim.id}>
                <div>
                  <h3>{claim.titulo}</h3>
                  <p className="line-clamp-2">{claim.descripcion}</p>
                  <div className="cf-claim-meta">
                    {claim.ubicacion && <span className="inline-flex items-center gap-1"><MapPin size={14} aria-hidden="true" />{claim.ubicacion}</span>}
                    {claim.categoria && <span>{claim.categoria.nombre || claim.categoria}</span>}
                    {claim.fechaCreacion && <time dateTime={claim.fechaCreacion}>{new Date(claim.fechaCreacion).toLocaleDateString("es-AR")}</time>}
                  </div>
                </div>
                <StatusBadge status={claim.estado?.nombre || claim.estado} />
              </li>
            ))}
          </ul>
        )}
      </section>
    </>
  );
}
