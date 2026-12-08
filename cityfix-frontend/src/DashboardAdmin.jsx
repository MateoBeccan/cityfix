import { createElement, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, CircleAlert, ClipboardList, Layers, ListChecks, UsersRound } from "lucide-react";
import api from "./axios";
import Button from "./Button";
import EmptyState from "./EmptyState";
import { LoadingState, MetricStrip, PageHeading } from "./components/Workspace";

const sections = [
  { title: "Reclamos", description: "Revisá y gestioná los reclamos del sistema.", icon: ClipboardList, path: "/admin/claims" },
  { title: "Usuarios", description: "Consultá las cuentas y administrá sus roles.", icon: UsersRound, path: "/admin/users" },
  { title: "Categorías", description: "Configurá las categorías de los reclamos.", icon: Layers, path: "/admin/categories" },
  { title: "Estados", description: "Gestioná los estados de los reclamos.", icon: ListChecks, path: "/admin/statuses" },
];

export default function DashboardAdmin() {
  const [stats, setStats] = useState(null);
  const [error, setError] = useState(false);
  const [retry, setRetry] = useState(0);

  useEffect(() => {
    const request = new AbortController();
    Promise.all([
      api.get("/api/claims", { signal: request.signal }),
      api.get("/api/users", { signal: request.signal }),
    ]).then(([{ data: claims }, { data: users }]) => {
      setStats([
        { label: "Reclamos", value: claims.length },
        { label: "Usuarios", value: users.length },
        { label: "Pendientes", value: claims.filter(({ estado }) => estado?.nombre === "Pendiente").length },
        { label: "Resueltos", value: claims.filter(({ estado }) => estado?.nombre === "Resuelto").length },
      ]);
    }).catch(() => {
      if (!request.signal.aborted) setError(true);
    });
    return () => request.abort();
  }, [retry]);

  return (
    <>
      <PageHeading title="Panel de administración" description="Administrá los reclamos, los accesos y los catálogos de CityFix." />
      {stats && <MetricStrip items={stats} />}
      {!stats && !error && <LoadingState label="Cargando resumen…" />}
      {error && (
        <div className="cf-panel mb-6" role="alert">
          <EmptyState icon={CircleAlert} title="No pudimos cargar el resumen" action={<Button onClick={() => { setError(false); setRetry((value) => value + 1); }}>Reintentar</Button>} />
        </div>
      )}
      <section className="cf-panel overflow-hidden" aria-labelledby="gestion">
        <div className="cf-panel-title"><h2 id="gestion">Áreas de gestión</h2></div>
        <div className="cf-admin-links">
          {sections.map(({ title, description, icon, path }) => (
            <Link to={path} key={path}>
              <span className="cf-section-icon">{createElement(icon, { size: 21, "aria-hidden": true })}</span>
              <span><strong>{title}</strong><small>{description}</small></span>
              <ArrowRight size={19} aria-hidden="true" />
            </Link>
          ))}
        </div>
      </section>
    </>
  );
}
