import { useState, useEffect, useCallback } from 'react';
import { Link } from 'react-router-dom';
import api, { apiErrorMessage, isVersionConflict } from './axios';
import ListPagination, { LIST_PAGE_SIZE } from "./components/ListPagination";
import Button from './Button';
import { Plus } from 'lucide-react';
import { LoadingState, PageHeading } from './components/Workspace';
import ClaimCard from './ClaimCard';
import EmptyState from './EmptyState';

const Claims = () => {
  const [claims, setClaims] = useState([]);
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState(false);
  const [filter, setFilter] = useState('all');

  const fetchClaims = useCallback(async () => {
    setLoading(true);
    setLoadError(false);
    try {
      const response = await api.get('/api/claims/my-claims', { params: { page, size: LIST_PAGE_SIZE } });
      setClaims(response.data);
    } catch {
      setLoadError(true);
    } finally {
      setLoading(false);
    }
  }, [page]);

  useEffect(() => {
    fetchClaims();
  }, [fetchClaims]);

  const handleDelete = async (claimId) => {
    const claim = claims.find((item) => item.id === claimId);
    if (!claim || !window.confirm("¿Eliminar este reclamo?")) return;
    try {
      await api.delete(`/api/claims/${claimId}`, { params: { version: claim.version } });
      setClaims(claims.filter(c => c.id !== claimId));
    } catch (error) {
      if (isVersionConflict(error)) await fetchClaims();
      alert(apiErrorMessage(error, 'No pudimos eliminar el reclamo.'));
    }
  };

  // ----------------------------------------------
  // 🔥 FUNCIÓN DE NORMALIZACIÓN ULTRA SEGURA
  // ----------------------------------------------
  const normalize = (v) =>
    (v ?? "")
      .trim()
      .normalize("NFD")                 // separa letras de tildes
      .replace(/[\u0300-\u036f]/g, "") // elimina tildes
      .toLowerCase();                  // pasa a minúsculas

  // ----------------------------------------------
  // 🔥 FILTRO SEGURO
  // ----------------------------------------------
  const filteredClaims = claims.filter(claim => {
    if (filter === 'all') return true;

    const estado = normalize(claim.estado?.nombre || claim.estado);
    return estado === normalize(filter);
  });

  // ----------------------------------------------
  // 🔥 CONTADORES SEGUROS
  // ----------------------------------------------
  const getFilterCounts = () => ({
    all: claims.length,
    pendiente: claims.filter(c => normalize(c.estado?.nombre || c.estado) === "pendiente").length,
    "en proceso": claims.filter(c => normalize(c.estado?.nombre || c.estado) === "en proceso").length,
    resuelto: claims.filter(c => normalize(c.estado?.nombre || c.estado) === "resuelto").length
  });

  const counts = getFilterCounts();

  // ----------------------------------------------
  // LOADING
  // ----------------------------------------------
  return (
    <div>
      <PageHeading title="Mis reclamos" description="Consultá tus reportes y revisá su estado." action={
        <Link to="/claims/new" className="cf-button"><Plus size={18} aria-hidden="true" /> Nuevo reclamo</Link>
      } />
      {loading ? <LoadingState label="Cargando tus reclamos…" /> : loadError ? (
        <div className="cf-panel" role="alert">
          <EmptyState title="No pudimos cargar tus reclamos" action={<Button onClick={fetchClaims}>Reintentar</Button>} />
        </div>
      ) : (
      <>
      {/* FILTERS */}
      <div className="cf-panel p-3 mb-5">
        <div role="group" aria-label="Filtrar por estado" className="flex flex-wrap gap-2">
          {[
            { key: 'all', label: 'Todos', count: counts.all },
            { key: 'pendiente', label: 'Pendientes', count: counts.pendiente },
            { key: 'en proceso', label: 'En Proceso', count: counts['en proceso'] },
            { key: 'resuelto', label: 'Resueltos', count: counts.resuelto }
          ].map((f) => (
            <button
              key={f.key}
              onClick={() => setFilter(f.key)} aria-pressed={filter === f.key}
              className={`cf-button cf-button--sm ${
                filter === f.key
                  ? ''
                  : 'cf-button--secondary'
              }`}
            >
              {f.label} ({f.count})
            </button>
          ))}
        </div>
      </div>

      {/* CLAIMS GRID */}
      {filteredClaims.length === 0 ? (
        <div className="cf-panel">
          <EmptyState
            title="No hay reclamos"
            description={
              filter === 'all'
                ? 'Aún no has creado ningún reclamo.'
                : `No tienes reclamos ${filter}.`
            }
            action={
              <Link to="/claims/new" className="cf-button">
                Crear reclamo
              </Link>
            }
          />
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {filteredClaims.map((claim) => (
            <div key={claim.id}>
              <ClaimCard claim={claim} />
              <Button variant="secondary" onClick={() => handleDelete(claim.id)}>Eliminar reclamo</Button>
            </div>
          ))}
        </div>
      )}
      <ListPagination page={page} rows={claims.length} onPageChange={setPage} />
      </>
      )}
    </div>
  );
};

export default Claims;
