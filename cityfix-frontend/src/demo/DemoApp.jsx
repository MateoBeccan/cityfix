import { useEffect, useState } from "react";
import { Link, Navigate, NavLink, Route, Routes, useNavigate } from "react-router-dom";
import { ArrowRight, Clock3, FlaskConical } from "lucide-react";
import Button from "../Button";
import Footer from "../Footer";
import logo from "../assets/logo_cityfix.png";
import ClaimSummary from "../components/ClaimSummary";
import Dialog from "../components/Dialog";
import QuickFilters from "../components/QuickFilters";
import { LoadingState, PageHeading } from "../components/Workspace";
import EmptyState from "../EmptyState";
import DemoWorkspace from "./DemoWorkspace";
import { demoApi, demoErrorMessage, perspectives } from "./demoApi";
import useDemoSession from "./useDemoSession";
import "./demo.css";

const emptyFilters = { estado: "", categoria: "" };

function Welcome({ creationEnabled, busy, start }) {
  return (
    <div className="cf-container cf-hero cf-demo-welcome">
      <div className="cf-hero-copy">
        <h1>Probá CityFix.<br /><span>Seguí un reclamo.</span></h1>
        <p>Recorré una misma situación desde tres perspectivas. Los datos son ficticios y temporales.</p>
        <div className="cf-actions">
          <Link className="cf-button cf-button--outline" to="/feed">Explorar la comunidad <ArrowRight size={17} aria-hidden="true" /></Link>
        </div>
      </div>
      <section className="cf-journey cf-demo-roles" aria-labelledby="elegir-perspectiva">
        <h2 id="elegir-perspectiva">Elegí cómo empezar</h2>
        <p>Sin cuenta ni contraseña. Podés cambiar de perspectiva durante la sesión.</p>
        <div className="cf-demo-role-list">
          {Object.entries(perspectives).map(([id, { name, description }]) => (
            <button type="button" key={id} onClick={() => start(id)} disabled={busy || !creationEnabled}>
              <span><strong>{name}</strong><small>{description}</small></span>
              <ArrowRight size={18} aria-hidden="true" />
            </button>
          ))}
        </div>
        {busy && <p role="status">Preparando tu escenario…</p>}
        {!creationEnabled && <p role="status">Por ahora podés explorar la comunidad. El inicio de sesiones está pausado.</p>}
      </section>
    </div>
  );
}

function PublicCommunity() {
  const [claims, setClaims] = useState(null);
  const [error, setError] = useState("");
  const [retry, setRetry] = useState(0);
  const [filters, setFilters] = useState(emptyFilters);

  useEffect(() => {
    const controller = new AbortController();
    demoApi.get("/community", { signal: controller.signal })
      .then(({ data }) => setClaims(data))
      .catch((failure) => {
        if (!controller.signal.aborted) setError(demoErrorMessage(failure, "No pudimos cargar la comunidad."));
      });
    return () => controller.abort();
  }, [retry]);

  const visible = claims?.filter((claim) => (!filters.estado || claim.status === filters.estado)
    && (!filters.categoria || claim.category === filters.categoria));
  return (
    <div className="cf-container cf-main">
      <PageHeading title="Reclamos de la comunidad"
        description="Explorá una muestra fija de reclamos ficticios de CityFix." />
      {claims && <QuickFilters filters={filters} categories={[...new Set(claims.map(({ category }) => category))]}
        onChange={(key, value) => setFilters({ ...filters, [key]: value })} onReset={() => setFilters(emptyFilters)} />}
      {error && <div className="cf-error" role="alert">
        <p>{error}</p>
        <Button variant="secondary" onClick={() => { setError(""); setRetry(retry + 1); }}>Reintentar</Button>
      </div>}
      {!claims && !error && <LoadingState label="Cargando reclamos públicos…" />}
      {visible?.length === 0 && <EmptyState title="No hay reclamos con esos filtros" />}
      <div className="cf-demo-claims">
        {visible?.map((claim) => <article key={claim.title} className="cf-panel cf-claim-card"><ClaimSummary {...claim} /></article>)}
      </div>
    </div>
  );
}

function SessionBar({ ticket, remaining, busy, workspace, change, confirm }) {
  const minutes = Math.floor(remaining / 60);
  const seconds = String(remaining % 60).padStart(2, "0");
  return (
    <section className="cf-demo-bar" aria-label="Controles de demostración">
      <div className="cf-container cf-demo-bar-inner">
        <span className="cf-demo-mode"><FlaskConical size={18} aria-hidden="true" /> Modo demostración</span>
        <label className="cf-demo-perspective">
          <span>Perspectiva</span>
          <select value={ticket.perspective} disabled={busy} onChange={(event) => change(event.target.value)}>
            {Object.entries(perspectives).map(([id, { name }]) => <option key={id} value={id}>{name}</option>)}
          </select>
        </label>
        <span className="cf-demo-time">
          <Clock3 size={17} aria-hidden="true" /><span className="sr-only">Tiempo restante </span>
          <time dateTime={`PT${remaining}S`}>{minutes}:{seconds}</time>
        </span>
        <div className="cf-demo-bar-actions">
          <Button size="sm" variant="secondary" disabled={busy || workspace?.quotas.resets === 0}
            onClick={() => confirm("reset")}>Reiniciar</Button>
          <Button size="sm" variant="secondary" disabled={busy} onClick={() => confirm("end")}>Finalizar</Button>
        </div>
      </div>
    </section>
  );
}

export default function DemoApp({ creationEnabled }) {
  const session = useDemoSession();
  const navigate = useNavigate();
  const [confirmation, setConfirmation] = useState(null);
  const [scenario, setScenario] = useState(0);
  const { ticket, workspace, busy, error, notice, remaining, run } = session;

  function start(perspective) {
    run(async ({ request, accept, loadWorkspace, announce }) => {
      setConfirmation(null);
      accept(await request("post", "/sessions", { perspective }, true));
      announce("");
      navigate("/dashboard");
      await loadWorkspace();
    }, "No pudimos preparar la demostración. Volvé a intentar.");
  }

  function change(perspective) {
    run(async ({ request, accept, loadWorkspace, announce }) => {
      accept(await request("put", "/session/perspective", { perspective }));
      announce("");
      navigate("/dashboard");
      await loadWorkspace();
    });
  }

  function confirm() {
    if (confirmation === "reset") {
      run(async ({ request, accept, loadWorkspace, announce }) => {
        accept(await request("post", "/session/reset"));
        setConfirmation(null);
        setScenario((value) => value + 1);
        announce("Recuperaste el escenario inicial.");
        navigate("/dashboard");
        await loadWorkspace();
      });
      return;
    }
    run(async ({ request, clear }) => {
      await request("delete", "/session");
      clear("Finalizaste la sesión de demostración.");
      setConfirmation(null);
      navigate("/");
    });
  }

  return (
    <div className="cf-shell cf-demo">
      <header className="cf-header">
        <a className="cf-skip" href="#contenido">Saltar al contenido</a>
        <div className="cf-container cf-header-inner">
          <Link className="cf-brand" to={ticket ? "/dashboard" : "/"}><img src={logo} width="32" height="32" alt="" /> CityFix</Link>
          <nav className="cf-demo-nav" aria-label="Navegación principal">
            <NavLink to="/feed">Comunidad</NavLink>
            <NavLink to={ticket ? "/dashboard" : "/"} end>{ticket ? "Mi escenario" : "Probar la demo"}</NavLink>
          </nav>
        </div>
      </header>
      {ticket && <SessionBar {...{ ticket, remaining, busy, workspace, change }} confirm={setConfirmation} />}
      <main id="contenido" tabIndex={-1} className="cf-demo-main">
        {(error || notice) && <div className="cf-container cf-demo-messages">
          {error && <p className="cf-error" role="alert">{error}</p>}
          {notice && <p className="cf-demo-notice" role="status">{notice}</p>}
        </div>}
        <Routes>
          <Route path="/" element={ticket ? <Navigate to="/dashboard" replace /> : <Welcome {...{ creationEnabled, busy, start }} />} />
          <Route path="/feed" element={<PublicCommunity />} />
          <Route path="/dashboard" element={ticket ? (
            <div className="cf-container cf-main">
              {workspace ? <DemoWorkspace key={`${workspace.perspective}-${scenario}`} {...{ workspace, run, busy, error }} />
                : busy || !error ? <LoadingState label="Cargando tu escenario…" />
                  : <Button onClick={() => run(({ loadWorkspace }) => loadWorkspace())}>Volver a cargar el escenario</Button>}
            </div>
          ) : <Navigate to="/" replace />} />
          <Route path="*" element={<Navigate to={ticket ? "/dashboard" : "/"} replace />} />
        </Routes>
      </main>
      <Footer />
      {ticket && confirmation && (
        <Dialog title={confirmation === "reset" ? "Reiniciar el escenario" : "Finalizar la demo"}
          onClose={() => { if (!busy) setConfirmation(null); }}>
          <p>{confirmation === "reset"
            ? "Se reemplazarán los cambios de práctica por los datos iniciales. El tiempo y las cuotas utilizadas se conservan."
            : "Se cerrará la sesión y se descartarán tus datos de práctica."}</p>
          {error && <p className="cf-error" role="alert">{error}</p>}
          <div className="cf-actions mt-5">
            <Button variant="secondary" disabled={busy} autoFocus onClick={() => setConfirmation(null)}>Cancelar</Button>
            <Button variant="danger" disabled={busy} onClick={confirm}>
              {confirmation === "reset" ? "Reiniciar escenario" : "Finalizar sesión"}
            </Button>
          </div>
        </Dialog>
      )}
    </div>
  );
}
