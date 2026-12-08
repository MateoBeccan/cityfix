import { useCallback, useEffect, useState } from "react";
import { CircleAlert, Plus, SearchX } from "lucide-react";
import { Link } from "react-router-dom";
import api from "../axios";
import { useAuth } from "../AuthContext";
import Button from "../Button";
import ClaimCard from "../ClaimCard";
import EmptyState from "../EmptyState";
import QuickFilters from "../components/QuickFilters";
import { LoadingState, PageHeading } from "../components/Workspace";

const defaultFilters = { estado: "", categoria: "", orden: "recientes" };

export default function Feed() {
  const { user } = useAuth();
  const [claims, setClaims] = useState([]);
  const [page, setPage] = useState(0);
  const [hasMore, setHasMore] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState(false);
  const [retry, setRetry] = useState(0);
  const [filters, setFilters] = useState(defaultFilters);
  const [catalog, setCatalog] = useState([]);
  const [visibleCategories, setVisibleCategories] = useState([]);

  useEffect(() => {
    const request = new AbortController();
    if (!user) return;
    api.get("/api/categories", { signal: request.signal })
      .then(({ data }) => setCatalog(data))
      .catch(() => {});
    return () => request.abort();
  }, [user]);

  useEffect(() => {
    const request = new AbortController();
    setLoading(true);
    setError(false);
    api.get("/api/claims/feed", { params: { page, ...filters }, signal: request.signal })
      .then(({ data }) => {
        const newClaims = data?.content || [];
        setVisibleCategories((names) => [...new Set([...names, ...newClaims.map(({ categoriaNombre, categoria }) => categoriaNombre || (typeof categoria === "string" ? categoria : categoria?.nombre)).filter(Boolean)])]);
        setClaims((previous) => page === 0 ? newClaims : [...previous, ...newClaims.filter((claim) => !previous.some(({ id }) => id === claim.id))]);
        setHasMore(Boolean(data && !data.last));
      })
      .catch(() => {
        if (!request.signal.aborted) setError(true);
      })
      .finally(() => {
        if (!request.signal.aborted) setLoading(false);
      });
    return () => request.abort();
  }, [page, filters, retry, user?.id]);

  const observeLoadMore = useCallback((element) => {
    if (!element || !hasMore || loading || error) return;
    const observer = new IntersectionObserver(([entry]) => {
      if (!entry.isIntersecting) return;
      observer.disconnect();
      setLoading(true);
      setPage((current) => current + 1);
    });
    observer.observe(element);
    return () => observer.disconnect();
  }, [hasMore, loading, error]);

  const changeFilters = (next) => {
    setLoading(true);
    setClaims([]);
    setHasMore(false);
    setPage(0);
    setFilters(next);
  };

  const categories = [...new Set([...visibleCategories, ...catalog.map(({ nombre }) => nombre)])].sort((a, b) => a.localeCompare(b, "es-AR"));
  const activeFilters = Boolean(filters.estado || filters.categoria);
  const createLink = (text) => (
    <Link className="cf-button" to={user ? "/claims/new" : "/login"}>
      <Plus size={18} aria-hidden="true" />{text}
    </Link>
  );

  return (
    <div className="cf-feed">
      <PageHeading
        title="Reclamos públicos"
        description="Consultá los problemas reportados por la comunidad y el estado de cada reclamo."
        action={createLink("Nuevo reclamo")}
      />
      <QuickFilters
        filters={filters}
        onChange={(name, value) => changeFilters({ ...filters, [name]: value })}
        onReset={activeFilters ? () => changeFilters(defaultFilters) : null}
        categories={categories}
      />
      <div className="cf-claim-list">
        {claims.map((claim) => <ClaimCard key={claim.id} claim={claim} />)}
      </div>
      {loading && <LoadingState label={page ? "Cargando más reclamos…" : "Cargando reclamos…"} />}
      {error && (
        <div className="cf-panel mt-4" role="alert">
          <EmptyState icon={CircleAlert} title="No pudimos cargar los reclamos" description="Volvé a intentar para actualizar la lista." action={<Button onClick={() => setRetry((value) => value + 1)}>Reintentar</Button>} />
        </div>
      )}
      {!loading && !error && claims.length === 0 && (
        <div className="cf-panel">
          <EmptyState
            icon={activeFilters ? SearchX : undefined}
            title={activeFilters ? "No hay resultados para estos filtros" : "Todavía no hay reclamos públicos"}
            description={activeFilters ? "Probá con otro estado o categoría." : "Los reclamos de la comunidad se van a mostrar acá."}
            action={activeFilters ? <Button variant="secondary" onClick={() => changeFilters(defaultFilters)}>Limpiar filtros</Button> : createLink(user ? "Crear reclamo" : "Iniciar sesión")}
          />
        </div>
      )}
      {hasMore && !loading && !error && (
        <div ref={observeLoadMore} className="mt-4 text-center">
          <Button variant="secondary" onClick={() => { setLoading(true); setPage((value) => value + 1); }}>Cargar más reclamos</Button>
        </div>
      )}
      {!hasMore && !loading && !error && claims.length > 0 && (
        <p className="mt-6 text-center text-sm text-gray-600">Mostrando todos los reclamos disponibles</p>
      )}
    </div>
  );
}
