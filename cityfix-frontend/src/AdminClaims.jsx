import { useState, useEffect, useCallback } from "react";
import { motion as Motion } from "framer-motion";
import api, { apiErrorMessage, isVersionConflict } from "./axios";
import ListPagination, { LIST_PAGE_SIZE } from "./components/ListPagination";
import Button from "./Button";
import EmptyState from "./EmptyState";
import Dialog from "./components/Dialog";
import { LoadingState } from "./components/Workspace";
import { useToast } from "./ToastProvider";
import StatusBadge from "./StatusBadge";
import { useAuth } from "./AuthContext";

export default function AdminClaims() {
  const { token } = useAuth();
  const { showToast } = useToast();
  const [loadError, setLoadError] = useState(false);
  const [saving, setSaving] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);

  const [claims, setClaims] = useState([]);
  const [filteredClaims, setFilteredClaims] = useState([]);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);

  // Filtros
  const [filterStatus, setFilterStatus] = useState("Todos");
  const [filterCategory, setFilterCategory] = useState("Todas");
  const [filterUser, setFilterUser] = useState("");

  // Panel lateral
  const [selectedClaim, setSelectedClaim] = useState(null);
  const [newStatus, setNewStatus] = useState("");

  const fetchClaims = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const res = await api.get("/api/claims", {
        params: { page, size: LIST_PAGE_SIZE },
      });
      setClaims(res.data);
      setFilteredClaims(res.data);
    } catch {
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    fetchClaims();
  }, [fetchClaims]);

  // ⭐ Aplicar filtros dinámicos
  useEffect(() => {
    let data = [...claims];

    if (filterStatus !== "Todos") {
      data = data.filter(
        (c) => c.estado?.nombre?.toLowerCase() === filterStatus.toLowerCase()
      );
    }

    if (filterCategory !== "Todas") {
      data = data.filter(
        (c) =>
          c.categoria?.nombre?.toLowerCase() ===
          filterCategory.toLowerCase()
      );
    }

    if (filterUser.trim() !== "") {
      data = data.filter((c) =>
        c.usuario?.nombre?.toLowerCase().includes(filterUser.toLowerCase())
      );
    }

    setFilteredClaims(data);
  }, [filterStatus, filterCategory, filterUser, claims]);

  // ⭐ Cambiar estado
  const handleStatusUpdate = async () => {
    if (!selectedClaim || saving) return;
    if (!newStatus) return showToast("Seleccioná un estado.", "warning");
    setSaving(true);

    try {
      await api.put(
        `/api/claims/${selectedClaim.id}/status`,
        {
          estadoNombre: newStatus,
          version: selectedClaim.version,
          descripcion: "Actualizado por administrador",
        },
        { headers: { Authorization: `Bearer ${token}` } }
      );

      showToast("Estado actualizado.", "success");
      fetchClaims();
      setSelectedClaim(null);
      setNewStatus("");
    } catch (error) {
      if (isVersionConflict(error)) {
        setSelectedClaim(null);
        setNewStatus("");
        await fetchClaims();
      }
      showToast(apiErrorMessage(error, "No pudimos actualizar el estado."), "error");
    } finally {
      setSaving(false);
    }
  };

  //  Eliminar reclamo
  const handleDelete = async () => {
    setSaving(true);

    try {
      await api.delete(`/api/claims/admin/${selectedClaim.id}`, {
        headers: { Authorization: `Bearer ${token}` },
        params: { version: selectedClaim.version },
      });

      showToast("Reclamo eliminado.", "success");
      fetchClaims();
      setSelectedClaim(null);
      setNewStatus("");
    } catch (error) {
      if (isVersionConflict(error)) {
        setSelectedClaim(null);
        await fetchClaims();
      }
      showToast(apiErrorMessage(error, "No pudimos eliminar el reclamo."), "error");
    } finally {
      setSaving(false);
      setConfirmDelete(false);
    }
  };


  return (
    <div className="space-y-6">

      {/* HEADER */}
      <Motion.div
        className="cf-page-heading"
        initial={{ y: -20, opacity: 0 }}
        animate={{ y: 0, opacity: 1 }}
      >
        <h1>Gestión de reclamos</h1>
        <p className="text-gray-600">Administra todos los reclamos del sistema</p>
      </Motion.div>

      {/* FILTROS */}
      <div className="cf-panel p-4 grid sm:grid-cols-3 gap-4">
        <div>
          <label htmlFor="admin-filterStatus" className="font-semibold text-gray-700">Estado</label>
          <select
            className="w-full mt-1 border rounded-lg p-2"
            id="admin-filterStatus" value={filterStatus}
            onChange={(e) => setFilterStatus(e.target.value)}
          >
            <option>Todos</option>
            <option>Pendiente</option>
            <option>En Proceso</option>
            <option>Resuelto</option>
            <option>Rechazado</option>
          </select>
        </div>

        <div>
          <label htmlFor="admin-filterCategory" className="font-semibold text-gray-700">Categoría</label>
          <select
            className="w-full mt-1 border rounded-lg p-2"
            id="admin-filterCategory" value={filterCategory}
            onChange={(e) => setFilterCategory(e.target.value)}
          >
            <option>Todas</option>
            {[...new Set(claims.map(({ categoria }) => categoria?.nombre).filter(Boolean))].sort((a, b) => a.localeCompare(b, "es-AR")).map((name) => (
              <option key={name} value={name}>{name}</option>
            ))}
          </select>
        </div>

        <div>
          <label htmlFor="admin-filterUser" className="font-semibold text-gray-700">Usuario</label>
          <input
            className="w-full mt-1 border rounded-lg p-2"
            placeholder="Nombre del usuario..."
            id="admin-filterUser" value={filterUser}
            onChange={(e) => setFilterUser(e.target.value)}
          />
        </div>
      </div>

      {/* TABLA */}
      <Motion.div
        className="cf-panel overflow-hidden"
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
      >
        <div className="cf-panel-title">
          <h2>Resultados</h2>
          {!loading && !loadError && <p role="status" className="text-sm text-gray-600">{filteredClaims.length} de {claims.length}</p>}
        </div>
        {loading ? <LoadingState label="Cargando reclamos…" /> : loadError ? (
          <div role="alert"><EmptyState title="No pudimos cargar los reclamos" action={<Button onClick={fetchClaims}>Reintentar</Button>} /></div>
        ) : filteredClaims.length === 0 ? (
          <EmptyState title="No hay reclamos que mostrar" description="Probá con otros filtros para ampliar la búsqueda." />
        ) : (
        <div className="cf-table-scroll" role="region" aria-label="Resultados de gestión" tabIndex={0}>
          <table className="w-full">
            <thead className="bg-blue-50">
              <tr>
                <th scope="col" className="px-4 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  ID
                </th>
                <th scope="col" className="px-4 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  Título
                </th>
                <th scope="col" className="px-4 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  Categoría
                </th>
                <th scope="col" className="px-4 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  Estado
                </th>
                <th scope="col" className="px-4 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  Usuario
                </th>
                <th scope="col" className="px-4 py-3 text-center text-xs font-semibold text-blue-800 uppercase">
                  Acciones
                </th>
              </tr>
            </thead>

            <tbody className="divide-y divide-gray-200">
              {filteredClaims.map((claim) => (
                <Motion.tr
                  key={claim.id}
                  className="hover:bg-gray-50"
                  initial={{ opacity: 0 }}
                  animate={{ opacity: 1 }}
                >
                  <td className="px-4 py-3">{claim.id}</td>
                  <td className="px-4 py-3">{claim.titulo}</td>
                  <td className="px-4 py-3">{claim.categoria?.nombre}</td>
                  <td className="px-4 py-3">
                    <StatusBadge status={claim.estado?.nombre} />
                  </td>
                  <td className="px-4 py-3">{claim.usuario?.nombre}</td>
                  <td className="px-4 py-3 text-center">
                    <Button size="sm" onClick={() => { setNewStatus(""); setSelectedClaim(claim); }}>
                      Ver
                    </Button>
                  </td>
                </Motion.tr>
              ))}
            </tbody>
          </table>
        </div>
        )}
        {!loading && !loadError && <ListPagination page={page} rows={claims.length} onPageChange={setPage} />}
      </Motion.div>

      {selectedClaim && (
        <Dialog
          title={confirmDelete ? "Eliminar reclamo" : `Reclamo #${selectedClaim.id}`}
          onClose={() => {
            if (saving) return;
            if (confirmDelete) setConfirmDelete(false);
            else { setSelectedClaim(null); setNewStatus(""); }
          }}
        >
          {confirmDelete ? (
            <>
              <p>Se eliminará de forma permanente el reclamo «{selectedClaim.titulo}».</p>
              <div className="cf-actions mt-5">
                <Button autoFocus variant="secondary" disabled={saving} onClick={() => setConfirmDelete(false)}>Cancelar</Button>
                <Button variant="danger" loading={saving} onClick={handleDelete}>Eliminar reclamo</Button>
              </div>
            </>
          ) : (
            <>
              <p className="text-xl font-bold">{selectedClaim.titulo}</p>
              <p className="mt-2 whitespace-pre-wrap text-gray-600">{selectedClaim.descripcion}</p>
              <dl className="my-4 grid grid-cols-2 gap-3 text-sm">
                <div><dt className="font-bold">Categoría</dt><dd>{selectedClaim.categoria?.nombre || "Sin categoría"}</dd></div>
                <div><dt className="font-bold">Estado actual</dt><dd><StatusBadge status={selectedClaim.estado?.nombre} /></dd></div>
                <div><dt className="font-bold">Usuario</dt><dd>{selectedClaim.usuario?.nombre}</dd></div>
                <div><dt className="font-bold">Fecha</dt><dd>{new Date(selectedClaim.fechaCreacion).toLocaleDateString("es-AR")}</dd></div>
              </dl>
              {selectedClaim.imagenUrl && <img src={selectedClaim.imagenUrl} alt={selectedClaim.titulo} className="mb-4 max-h-64 w-full rounded-lg object-cover" />}
              <form className="border-t border-gray-200 pt-4" onSubmit={(event) => { event.preventDefault(); handleStatusUpdate(); }}>
                <label className="grid gap-1 font-bold text-sm">
                  Nuevo estado
                  <select required value={newStatus} onChange={(event) => setNewStatus(event.target.value)} className="cf-select">
                    <option value="">Seleccioná un estado</option>
                    {["Pendiente", "En Proceso", "Resuelto", "Rechazado"].map((name) => <option key={name}>{name}</option>)}
                  </select>
                </label>
                <div className="cf-actions mt-4">
                  <Button loading={saving} type="submit">Actualizar estado</Button>
                  <Button disabled={saving} variant="danger" onClick={() => setConfirmDelete(true)}>Eliminar reclamo</Button>
                </div>
              </form>
            </>
          )}
        </Dialog>
      )}
    </div>
  );
}
