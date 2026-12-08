import { useId, useState } from "react";
import { ArrowRight, Heart, MessageCircle, Plus } from "lucide-react";
import Button from "../Button";
import EmptyState from "../EmptyState";
import StatusBadge from "../StatusBadge";
import ClaimSummary from "../components/ClaimSummary";
import Dialog from "../components/Dialog";
import QuickFilters from "../components/QuickFilters";
import { LoadingState, MetricStrip, PageHeading } from "../components/Workspace";
import { perspectives } from "./demoApi";

const emptyFilters = { estado: "", categoria: "" };
const headings = {
  CIUDADANO: ["Panel ciudadano", "Seguí tus reclamos de práctica y las novedades del escenario."],
  OPERADOR: ["Panel de operación", "Filtrá los reclamos de tu escenario y actualizá su estado."],
  ADMIN: ["Panel de administración", "Consultá métricas y probá cambios en los datos de tu escenario."],
};

function ChoiceField({ label, options, value, onChange, placeholder }) {
  const id = useId();
  return (
    <div className="cf-demo-field">
      <label htmlFor={id}>{label}</label>
      <select id={id} value={value} onChange={(event) => onChange(event.target.value)} required>
        {placeholder && <option value="" disabled>{placeholder}</option>}
        {options.map((option) => <option key={option.id} value={option.id}>{option.label}</option>)}
      </select>
    </div>
  );
}

function ClaimForm({ claim, workspace, busy, onSave, onCancel }) {
  const [template, setTemplate] = useState(claim?.template || "");
  const [location, setLocation] = useState(claim?.location || "");
  const enabled = new Set(workspace.categories.filter(({ enabled }) => enabled).map(({ id }) => id));
  const templates = workspace.options.templates.filter((item) => enabled.has(item.category));
  const selected = templates.find((item) => item.id === template);
  return (
    <form className="cf-demo-form" onSubmit={(event) => { event.preventDefault(); onSave({ template, location }); }}>
      <fieldset disabled={busy}>
        <ChoiceField label="Tipo de problema" options={templates.map(({ id, title }) => ({ id, label: title }))}
          value={selected ? template : ""} onChange={setTemplate} placeholder="Elegí un problema ficticio" />
        <ChoiceField label="Ubicación de práctica" options={workspace.options.locations} value={location}
          onChange={setLocation} placeholder="Elegí un sector ficticio" />
        {selected && <p className="cf-demo-form-note">{selected.description}</p>}
        {!templates.length && <p className="cf-demo-form-note">Todas las categorías de práctica están pausadas.</p>}
        <div className="cf-actions">
          <Button type="submit" disabled={!selected || !location}>{claim ? "Guardar cambios" : "Crear reclamo"}</Button>
          <Button variant="secondary" onClick={onCancel}>Cancelar</Button>
        </div>
      </fieldset>
    </form>
  );
}

function StatusForm({ claim, options, busy, update }) {
  const [status, setStatus] = useState(claim.status);
  const [observation, setObservation] = useState("");
  return (
    <form className="cf-demo-form cf-demo-intro-form" onSubmit={(event) => {
      event.preventDefault();
      update({ status, observation, version: claim.version });
    }}>
      <fieldset disabled={busy}>
        <ChoiceField label="Nuevo estado" options={options.statuses} value={status} onChange={setStatus} />
        <ChoiceField label="Observación" options={options.observations} value={observation}
          onChange={setObservation} placeholder="Elegí una observación" />
        <Button type="submit" disabled={!observation || status === claim.status}>Guardar estado</Button>
      </fieldset>
    </form>
  );
}

function CommentForm({ options, busy, send }) {
  const [preset, setPreset] = useState("");
  async function submit(event) {
    event.preventDefault();
    if (await send(preset)) setPreset("");
  }
  return (
    <form className="cf-demo-form" onSubmit={submit}>
      <fieldset disabled={busy}>
        <ChoiceField label="Comentario predefinido" options={options} value={preset} onChange={setPreset}
          placeholder="Elegí un comentario" />
        <Button type="submit" disabled={!preset}>Comentar</Button>
      </fieldset>
    </form>
  );
}

function ClaimDetail({ detail, workspace, busy, error, close, reload, mutate }) {
  const [editing, setEditing] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const { claim, comments, history } = detail;
  const { perspective, options } = workspace;
  const owned = claim.authorId === workspace.actorId;
  const citizen = perspective === "CIUDADANO";
  const path = `/claims/${claim.id}`;
  const showHistory = !citizen || owned;

  return (
    <Dialog title={claim.title} onClose={close} className="cf-demo-detail">
      <div className="cf-demo-detail-meta">
        <StatusBadge status={claim.statusLabel} />
        <span>{claim.categoryLabel} · {claim.locationLabel}</span>
      </div>
      <p>{claim.description}</p>
      {error && <div className="cf-error" role="alert">
        <p>{error}</p><Button size="sm" variant="secondary" disabled={busy} onClick={reload}>Recargar detalle</Button>
      </div>}
      {perspective === "OPERADOR" && (
        <StatusForm key={claim.version} {...{ claim, options, busy }}
          update={(data) => mutate("put", `${path}/status`, data, "Estado actualizado.")} />
      )}
      {citizen && owned && !editing && (
        <Button variant="secondary" disabled={busy} onClick={() => setEditing(true)}>Editar reclamo</Button>
      )}
      {editing && <ClaimForm {...{ claim, workspace, busy }} onCancel={() => setEditing(false)}
        onSave={async (data) => {
          if (await mutate("put", path, { ...data, version: claim.version }, "Guardaste los cambios.")) setEditing(false);
        }} />}
      {perspective === "ADMIN" && !deleting && (
        <Button variant="secondary" disabled={busy} onClick={() => setDeleting(true)}>Eliminar reclamo de práctica</Button>
      )}
      {deleting && <div className="cf-demo-delete">
        <p>Se eliminarán el reclamo y su actividad del escenario.</p>
        <div className="cf-actions">
          <Button variant="secondary" disabled={busy} onClick={() => setDeleting(false)}>Cancelar</Button>
          <Button variant="danger" disabled={busy} onClick={() => mutate(
            "delete", `${path}?version=${claim.version}`, undefined, "Eliminaste el reclamo de práctica.", false,
          )}>Confirmar eliminación</Button>
        </div>
      </div>}
      {showHistory && <section className="cf-demo-activity">
        <h3>Historial</h3>
        {history.length ? <ul>{history.map((entry) => <li key={entry.id}>
          <strong>{entry.previousStatus} → {entry.status}</strong>
          <p>{entry.observation} <span className="cf-demo-muted">· {entry.author}</span></p>
        </li>)}</ul> : <p className="cf-demo-muted">Todavía no hay cambios de estado.</p>}
      </section>}
      <section className="cf-demo-activity">
        <h3>Comentarios</h3>
        {comments.length ? <ul>{comments.map((entry) => <li key={entry.id}>
          <strong>{entry.author}</strong><p>{entry.text}</p>
        </li>)}</ul> : <p className="cf-demo-muted">Todavía no hay comentarios.</p>}
        {citizen && <CommentForm options={options.comments} busy={busy}
          send={(preset) => mutate("post", `${path}/comments`, { preset }, "Agregaste el comentario.")} />}
      </section>
    </Dialog>
  );
}

function AdminModule({ tab, workspace, busy, mutate }) {
  if (tab === "users") return (
    <section className="cf-panel cf-demo-module">
      <h2>Usuarios ficticios</h2>
      <p className="cf-demo-muted">Las identidades y sus perfiles se pueden consultar.</p>
      <ul>{workspace.users.map((user) => <li key={user.id}>
        <strong>{user.name}</strong><span>{perspectives[user.perspective].name}</span>
      </li>)}</ul>
    </section>
  );
  if (tab === "categories") return (
    <section className="cf-panel cf-demo-module">
      <h2>Categorías de práctica</h2>
      <p className="cf-demo-muted">Una categoría pausada no se ofrece para nuevas altas ni ediciones.</p>
      <ul>{workspace.categories.map((category) => <li key={category.id}>
        <div><strong>{category.label}</strong><p className="cf-demo-muted">{category.enabled ? "Disponible" : "Pausada"}</p></div>
        <Button variant="secondary" size="sm" disabled={busy}
          aria-label={`${category.enabled ? "Pausar" : "Activar"} ${category.label}`}
          onClick={() => mutate("put", `/categories/${category.id}`, { enabled: !category.enabled }, "Actualizaste la categoría.")}>
          {category.enabled ? "Pausar" : "Activar"}
        </Button>
      </li>)}</ul>
    </section>
  );
  return (
    <section className="cf-panel cf-demo-module">
      <h2>Estados del escenario</h2>
      <p className="cf-demo-muted">Desde Operador podés aplicar estos estados a un reclamo.</p>
      <ul>{workspace.options.statuses.map(({ id, label }) => <li key={id}>
        <StatusBadge status={label} /><span>{workspace.claims.filter(({ status }) => status === id).length} reclamos</span>
      </li>)}</ul>
    </section>
  );
}

export default function DemoWorkspace({ workspace, run, busy, error }) {
  const [tab, setTab] = useState("claims");
  const [adding, setAdding] = useState(false);
  const [filters, setFilters] = useState(emptyFilters);
  const [selection, setSelection] = useState(null);
  const [detail, setDetail] = useState(null);
  const { perspective, claims, notifications, categories, quotas } = workspace;
  const citizen = perspective === "CIUDADANO";
  const admin = perspective === "ADMIN";
  const unread = notifications.filter(({ read }) => !read).length;
  const tabs = citizen ? [
    ["claims", "Feed de práctica"], ["mine", "Mis reclamos"], ["notifications", `Notificaciones (${unread})`],
  ] : [["claims", "Reclamos"], ...(admin ? [["users", "Usuarios"], ["categories", "Categorías"], ["statuses", "Estados"]] : [])];
  const visible = claims.filter((item) => (tab !== "mine" || item.authorId === workspace.actorId)
    && (!filters.estado || filters.estado === item.statusLabel)
    && (!filters.categoria || filters.categoria === item.categoryLabel));
  const [title, description] = headings[perspective];

  function open(id) {
    run(async ({ request }) => {
      setSelection(id);
      setDetail(null);
      setDetail(await request("get", `/claims/${id}`));
    }, "No pudimos cargar el reclamo.");
  }

  function close() {
    if (!busy) {
      setSelection(null);
      setDetail(null);
    }
  }

  function mutate(method, path, data, message, refreshDetail = true) {
    return run(async ({ request, loadWorkspace, announce }) => {
      await request(method, path, data);
      if (message) announce(message);
      if (!refreshDetail) {
        setDetail(null);
        setSelection(null);
      }
      await loadWorkspace();
      if (selection && refreshDetail) setDetail(await request("get", `/claims/${selection}`));
      return true;
    });
  }

  return (
    <>
      <PageHeading title={title} description={description} action={citizen && (
        <Button disabled={busy || adding || !quotas.claims || !quotas.mutations} onClick={() => setAdding(true)}>
          <Plus size={18} aria-hidden="true" /> Nuevo reclamo
        </Button>
      )} />
      {citizen && <p className="cf-demo-muted cf-demo-quota">Altas disponibles en esta sesión <strong>{quotas.claims}</strong></p>}
      {!citizen && <MetricStrip items={[
        { label: "Reclamos", value: claims.length },
        { label: "Pendientes", value: claims.filter(({ status }) => status === "PENDIENTE").length },
        { label: "En proceso", value: claims.filter(({ status }) => status === "EN_PROCESO").length },
        { label: admin ? "Usuarios ficticios" : "Resueltos",
          value: admin ? workspace.users.length : claims.filter(({ status }) => status === "RESUELTO").length },
      ]} />}
      {adding && <section className="cf-panel cf-demo-module">
        <h2>Nuevo reclamo de práctica</h2>
        <ClaimForm {...{ workspace, busy }} onCancel={() => setAdding(false)} onSave={(data) =>
          run(async ({ request, loadWorkspace, announce }) => {
            await request("post", "/claims", data);
            setAdding(false);
            setTab("mine");
            setFilters(emptyFilters);
            announce("Creaste el reclamo. Cambiá a Operador para actualizar su estado.");
            await loadWorkspace();
          })} />
      </section>}
      <nav className="cf-demo-tabs" aria-label="Secciones del escenario">
        {tabs.map(([key, label]) => <button key={key} type="button" aria-pressed={tab === key}
          disabled={busy} onClick={() => setTab(key)}>{label}</button>)}
      </nav>
      {(tab === "claims" || tab === "mine") && <>
        <QuickFilters filters={filters} categories={categories.map(({ label }) => label)}
          onChange={(key, value) => setFilters({ ...filters, [key]: value })} onReset={() => setFilters(emptyFilters)} />
        {visible.length === 0 && <EmptyState title="No hay reclamos con esos filtros" />}
        <div className="cf-demo-claims">
          {visible.map((claim) => <article key={claim.id} className="cf-panel cf-claim-card">
            <ClaimSummary {...claim} category={claim.categoryLabel} location={claim.locationLabel} status={claim.statusLabel} />
            <div className="cf-demo-claim-actions">
              {citizen && <button type="button" className="cf-claim-action" aria-pressed={claim.reacted} disabled={busy}
                onClick={() => mutate("put", `/claims/${claim.id}/reaction`, { active: !claim.reacted })}>
                <Heart size={17} fill={claim.reacted ? "currentColor" : "none"} aria-hidden="true" /> Me gusta ({claim.reactions})
              </button>}
              <span className="cf-demo-comment-count"><MessageCircle size={16} aria-hidden="true" />
                <span className="sr-only">Comentarios</span>{claim.comments}
              </span>
              <button type="button" className="cf-text-link" aria-label={`Ver detalle de ${claim.title}`}
                disabled={busy} onClick={() => open(claim.id)}>Ver detalle <ArrowRight size={17} aria-hidden="true" /></button>
            </div>
          </article>)}
        </div>
      </>}
      {tab === "notifications" && <section className="cf-panel cf-demo-module">
        <h2>Notificaciones de práctica</h2>
        {!notifications.length && <EmptyState title="No tenés notificaciones" />}
        <ul>{notifications.map((item) => <li key={item.id}>
          <div><strong>{item.title}</strong><p className="cf-demo-muted">Nuevo estado: {item.status}</p></div>
          <div className="cf-actions">
            <Button size="sm" variant="secondary" disabled={busy} onClick={() => open(item.claimId)}>Ver reclamo</Button>
            {!item.read && <Button size="sm" variant="secondary" disabled={busy}
              onClick={() => mutate("put", `/notifications/${item.id}/read`, undefined, "Marcaste la notificación como leída.")}>
              Marcar leída
            </Button>}
          </div>
        </li>)}</ul>
      </section>}
      {admin && tab !== "claims" && <AdminModule {...{ tab, workspace, busy, mutate }} />}
      {selection && !detail && <Dialog title="Detalle del reclamo" onClose={close}>
        {busy ? <LoadingState /> : <div className="cf-error" role="alert">
          <p>{error || "No pudimos cargar el reclamo."}</p>
          <Button variant="secondary" onClick={() => open(selection)}>Reintentar</Button>
        </div>}
      </Dialog>}
      {selection && detail && <ClaimDetail key={selection} {...{ detail, workspace, busy, error, mutate, close }}
        reload={() => open(selection)} />}
    </>
  );
}
