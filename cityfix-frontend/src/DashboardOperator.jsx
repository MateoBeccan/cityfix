import { useCallback, useEffect, useState } from "react";
import { CircleAlert, History } from "lucide-react";
import { Cell, Legend, Pie, PieChart, ResponsiveContainer, Tooltip } from "recharts";
import api, { apiErrorMessage, isVersionConflict } from "./axios";
import { useAuth } from "./AuthContext";
import { useToast } from "./ToastProvider";
import ListPagination, { LIST_PAGE_SIZE } from "./components/ListPagination";
import Button from "./Button";
import ClaimHistory from "./ClaimHistory";
import EmptyState from "./EmptyState";
import FormInput from "./FormInput";
import StatusBadge from "./StatusBadge";
import { LoadingState, MetricStrip, PageHeading } from "./components/Workspace";

const statuses = ["Pendiente", "En Proceso", "Resuelto", "Rechazado"];
const colors = ["#a4700b", "#4267a5", "#207a5b", "#a42935"];
const initialFilters = { status: "", category: "", user: "", from: "", to: "" };

function StatusOptions() {
  return statuses.map((name) => <option key={name} value={name}>{name}</option>);
}

export default function DashboardOperator() {
  const { token } = useAuth();
  const { showToast } = useToast();
  const [claims, setClaims] = useState([]);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);
  const [filters, setFilters] = useState(initialFilters);
  const [selectedClaim, setSelectedClaim] = useState(null);
  const [newStatus, setNewStatus] = useState("");
  const [description, setDescription] = useState("");
  const [saving, setSaving] = useState(false);
  const [historyClaim, setHistoryClaim] = useState(null);

  const fetchClaims = useCallback(async (signal) => {
    setLoading(true);
    setError(false);
    try {
      const { data } = await api.get("/api/claims", { signal, params: { page, size: LIST_PAGE_SIZE } });
      setClaims(data);
    } catch {
      if (!signal?.aborted) setError(true);
    } finally {
      if (!signal?.aborted) setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    const request = new AbortController();
    fetchClaims(request.signal);
    return () => request.abort();
  }, [fetchClaims]);

  const changeFilter = (name, value) => setFilters((current) => ({ ...current, [name]: value }));

  const filtered = claims.filter((claim) => (
    (!filters.status || claim.estado?.nombre === filters.status) &&
    (!filters.category || claim.categoria?.nombre === filters.category) &&
    (!filters.user || claim.usuario?.nombre?.toLowerCase().includes(filters.user.toLowerCase())) &&
    (!filters.from || new Date(claim.fechaCreacion) >= new Date(filters.from)) &&
    (!filters.to || new Date(claim.fechaCreacion) <= new Date(filters.to))
  ));
  const categories = [...new Set(claims.map(({ categoria }) => categoria?.nombre).filter(Boolean))].sort((a, b) => a.localeCompare(b, "es-AR"));
  const chartData = statuses.map((name) => ({ name, value: claims.filter(({ estado }) => estado?.nombre === name).length }));
  const metrics = [{ label: "Reclamos en esta página", value: claims.length }, ...chartData.map(({ name, value }) => ({ label: name, value }))];

  function closeEditor() {
    setSelectedClaim(null);
    setNewStatus("");
    setDescription("");
  }

  async function handleStatusUpdate(event) {
    event.preventDefault();
    if (!selectedClaim || !newStatus || saving) return;

    setSaving(true);
    try {
      await api.put(
        `/api/claims/${selectedClaim.id}/status`,
        { estadoNombre: newStatus, descripcion: description, version: selectedClaim.version },
        { headers: { Authorization: `Bearer ${token}` } },
      );
      closeEditor();
      showToast("Estado actualizado.", "success");
      fetchClaims();
    } catch (error) {
      if (isVersionConflict(error)) {
        closeEditor();
        await fetchClaims();
      }
      showToast(apiErrorMessage(error, "No pudimos actualizar el estado."), "error");
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="space-y-6">
      <PageHeading title="Panel de operación" description="Filtrá reclamos, actualizá su estado y consultá el historial." />
      {loading ? <LoadingState label="Cargando reclamos…" /> : error ? (
        <div className="cf-panel" role="alert">
          <EmptyState icon={CircleAlert} title="No pudimos cargar los reclamos" action={<Button onClick={() => fetchClaims()}>Reintentar</Button>} />
        </div>
      ) : (
        <>
          <MetricStrip items={metrics} />
          <section className="cf-panel overflow-hidden" aria-labelledby="reclamos-operacion">
            <div className="cf-panel-title">
              <h2 id="reclamos-operacion">Reclamos</h2>
              <p className="text-sm text-gray-600" role="status">{filtered.length} de {claims.length}</p>
            </div>
            <fieldset className="cf-operator-filters" aria-label="Filtrar reclamos">
              <label>
                Estado
                <select value={filters.status} onChange={(event) => changeFilter("status", event.target.value)}>
                  <option value="">Todos</option>
                  <StatusOptions />
                </select>
              </label>
              <label>
                Categoría
                <select value={filters.category} onChange={(event) => changeFilter("category", event.target.value)}>
                  <option value="">Todas</option>
                  {categories.map((name) => <option key={name} value={name}>{name}</option>)}
                </select>
              </label>
              <FormInput label="Nombre del usuario" value={filters.user} onChange={(event) => changeFilter("user", event.target.value)} />
              <FormInput label="Desde" type="date" value={filters.from} onChange={(event) => changeFilter("from", event.target.value)} />
              <FormInput label="Hasta" type="date" value={filters.to} onChange={(event) => changeFilter("to", event.target.value)} />
              {Object.values(filters).some(Boolean) && (
                <Button variant="secondary" size="sm" onClick={() => setFilters(initialFilters)}>Limpiar filtros</Button>
              )}
            </fieldset>
            {filtered.length === 0 ? <EmptyState title="No hay reclamos que mostrar" description="Probá con otros filtros para ampliar la búsqueda." /> : (
              <div className="cf-table-scroll" role="region" aria-label="Tabla de reclamos" tabIndex={0}>
                <table className="cf-table">
                  <thead>
                    <tr>{["ID", "Título", "Categoría", "Usuario", "Fecha", "Estado", "Acciones"].map((label) => <th key={label} scope="col">{label}</th>)}</tr>
                  </thead>
                  <tbody>
                    {filtered.map((claim) => (
                      <tr key={claim.id}>
                        <td>{claim.id}</td>
                        <td className="font-bold">{claim.titulo}</td>
                        <td>{claim.categoria?.nombre || "Sin categoría"}</td>
                        <td>{claim.usuario?.nombre || "Desconocido"}</td>
                        <td>{new Date(claim.fechaCreacion).toLocaleDateString("es-AR")}</td>
                        <td><StatusBadge status={claim.estado?.nombre} /></td>
                        <td>
                          <div className="flex flex-wrap gap-2">
                            <Button variant="secondary" size="sm" onClick={() => { closeEditor(); setSelectedClaim(claim); }}>Cambiar estado</Button>
                            <button className="cf-icon-button" type="button" aria-label={`Ver historial del reclamo ${claim.id}`} onClick={() => setHistoryClaim(claim.id)}>
                              <History size={19} aria-hidden="true" />
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
            <ListPagination page={page} rows={claims.length} onPageChange={setPage} />
          </section>
          {selectedClaim && (
            <section className="cf-panel p-4 sm:p-6" aria-labelledby="actualizar-estado">
              <h2 id="actualizar-estado" className="mb-4 text-xl font-bold">Actualizar estado del reclamo #{selectedClaim.id}</h2>
              <form className="space-y-4" onSubmit={handleStatusUpdate}>
                <label className="grid gap-1 text-sm font-bold">
                  Nuevo estado
                  <select autoFocus required className="cf-select" value={newStatus} onChange={(event) => setNewStatus(event.target.value)}>
                    <option value="">Seleccioná un estado</option>
                    <StatusOptions />
                  </select>
                </label>
                <label className="grid gap-1 text-sm font-bold">
                  Descripción (opcional)
                  <textarea maxLength={500} rows={3} className="cf-select font-normal" value={description} onChange={(event) => setDescription(event.target.value)} />
                </label>
                <div className="cf-actions">
                  <Button loading={saving} type="submit">Guardar cambios</Button>
                  <Button disabled={saving} variant="secondary" onClick={closeEditor}>Cancelar</Button>
                </div>
              </form>
            </section>
          )}
          <section className="cf-panel p-4 sm:p-6" aria-labelledby="distribucion">
            <h2 id="distribucion" className="text-lg font-bold">Distribución por estado</h2>
            {claims.length ? (
              <div className="h-[230px] w-full">
                <ResponsiveContainer width="100%" height="100%">
                  <PieChart>
                    <Pie data={chartData} nameKey="name" dataKey="value" innerRadius={38} outerRadius={72} isAnimationActive={false}>
                      {chartData.map(({ name }, index) => <Cell key={name} fill={colors[index]} />)}
                    </Pie>
                    <Tooltip />
                    <Legend />
                  </PieChart>
                </ResponsiveContainer>
              </div>
            ) : <p className="mt-2 text-gray-600">Todavía no hay reclamos para graficar.</p>}
          </section>
        </>
      )}
      {historyClaim && <ClaimHistory claimId={historyClaim} onClose={() => setHistoryClaim(null)} />}
    </div>
  );
}
