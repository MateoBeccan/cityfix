import { useEffect, useState } from "react";
import api from "./axios";
import { useAuth } from "./AuthContext";
import ListPagination, { LIST_PAGE_SIZE } from "./components/ListPagination";
import Button from "./Button";
import EmptyState from "./EmptyState";
import StatusBadge from "./StatusBadge";
import Dialog from "./components/Dialog";
import { LoadingState } from "./components/Workspace";

export default function ClaimHistory({ claimId, onClose }) {
  const { token } = useAuth();
  const [page, setPage] = useState(0);
  const [history, setHistory] = useState(null);
  const [error, setError] = useState(false);
  const [retry, setRetry] = useState(0);

  useEffect(() => {
    const request = new AbortController();
    api.get(`/api/claims/${claimId}/history`, { signal: request.signal, params: { page, size: LIST_PAGE_SIZE }, headers: { Authorization: `Bearer ${token}` } })
      .then(({ data }) => setHistory(data))
      .catch(() => { if (!request.signal.aborted) setError(true); });
    return () => request.abort();
  }, [claimId, token, retry, page]);

  return (
    <Dialog title={`Historial del reclamo #${claimId}`} onClose={onClose}>
      {error ? (
        <div role="alert">
          <EmptyState title="No pudimos cargar el historial" action={<Button onClick={() => { setError(false); setRetry((value) => value + 1); }}>Reintentar</Button>} />
        </div>
      ) : !history ? <LoadingState label="Cargando historial…" /> : history.length === 0 ? (
        <EmptyState title="Todavía no hay cambios registrados" />
      ) : (
        <ol className="space-y-3">
          {history.map((item, index) => (
            <li key={item.id ?? index} className="cf-panel p-3">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <StatusBadge status={item.status?.nombre} />
                <time dateTime={item.changedAt} className="text-sm text-gray-600">{new Date(item.changedAt).toLocaleString("es-AR")}</time>
              </div>
              <p className="mt-2 text-sm">Actualizado por {item.changedBy?.nombre || "usuario desconocido"}</p>
              {item.description && <p className="mt-2 text-gray-600">{item.description}</p>}
            </li>
          ))}
        </ol>
      )}
      {!error && history && <ListPagination page={page} rows={history.length} onPageChange={setPage} />}
    </Dialog>
  );
}
