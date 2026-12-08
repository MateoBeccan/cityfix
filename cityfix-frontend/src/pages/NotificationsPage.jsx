import { useEffect, useState } from "react";
import { Bell, CheckCircle2, Heart, MessageCircle, Trash2 } from "lucide-react";
import api from "../axios";
import Button from "../Button";
import EmptyState from "../EmptyState";
import Dialog from "../components/Dialog";
import { LoadingState, PageHeading } from "../components/Workspace";
import { useToast } from "../ToastProvider";

const icons = {
  ESTADO: <CheckCircle2 size={21} aria-hidden="true" />,
  COMENTARIO: <MessageCircle size={21} aria-hidden="true" />,
  SISTEMA: <Heart size={21} aria-hidden="true" />,
};

export default function NotificationsPage() {
  const { showToast } = useToast();
  const [notifications, setNotifications] = useState([]);
  const [selected, setSelected] = useState(null);
  const [confirmClear, setConfirmClear] = useState(false);
  const [loading, setLoading] = useState(true);
  const [updating, setUpdating] = useState(false);
  const [error, setError] = useState(false);
  const [page, setPage] = useState(0);
  const [failedPage, setFailedPage] = useState(0);
  const [hasMore, setHasMore] = useState(true);

  const loadNotifications = async (pageNum = 0, signal) => {
    setLoading(true);
    setError(false);
    try {
      const res = await api.get(`/api/notifications/paged?page=${pageNum}&size=10`, { signal });
      setNotifications((items) => pageNum === 0 ? res.data.content : [...items, ...res.data.content]);
      setHasMore(!res.data.last);
      setPage(pageNum);
    } catch {
      if (!signal?.aborted) {
        setFailedPage(pageNum);
        setError(true);
      }
    } finally {
      if (!signal?.aborted) setLoading(false);
    }
  };

  useEffect(() => {
    const request = new AbortController();
    loadNotifications(0, request.signal);
    return () => request.abort();
  }, []);

  const openNotification = async (notification) => {
    setSelected(notification);
    try {
      await api.post(`/api/notifications/${notification.id}/read`);
      setNotifications((items) => items.map((item) => item.id === notification.id ? { ...item, leido: true } : item));
    } catch {
      showToast("No pudimos marcar la notificación como leída.", "error");
    }
  };

  const clearAll = async () => {
    setUpdating(true);
    try {
      await api.post("/api/notifications/clear");
      setNotifications([]);
      setPage(0);
      setHasMore(false);
      setConfirmClear(false);
      showToast("Notificaciones eliminadas.", "success");
    } catch {
      setConfirmClear(false);
      showToast("No pudimos eliminar las notificaciones.", "error");
    } finally {
      setUpdating(false);
    }
  };

  const markAllRead = async () => {
    setUpdating(true);
    try {
      await api.post("/api/notifications/mark-all-read");
      setNotifications((items) => items.map((item) => ({ ...item, leido: true })));
    } catch {
      showToast("No pudimos marcar las notificaciones como leídas.", "error");
    } finally {
      setUpdating(false);
    }
  };

  return (
    <div className="cf-feed">
      <PageHeading title="Notificaciones" description="Consultá las novedades de tus reclamos y de CityFix." action={
        notifications.length > 0 && (
          <div className="cf-actions">
            <Button variant="secondary" disabled={updating} onClick={markAllRead}>Marcar todas como leídas</Button>
            <Button variant="outline" disabled={updating} onClick={() => setConfirmClear(true)}><Trash2 size={17} aria-hidden="true" /> Limpiar</Button>
          </div>
        )
      } />
      <section className="cf-panel overflow-hidden" aria-label="Bandeja de notificaciones">
        {notifications.length > 0 && (
          <ul className="cf-notifications">
            {notifications.map((notification) => (
              <li key={notification.id}>
                <button type="button" onClick={() => openNotification(notification)}>
                  <span className="cf-section-icon">{icons[notification.tipo] || <Bell size={21} aria-hidden="true" />}</span>
                  <span className="min-w-0">
                    <strong className="block">{notification.titulo}</strong>
                    <span className="block truncate text-gray-600">{notification.mensaje}</span>
                    <time dateTime={notification.fecha} className="text-sm text-gray-600">{new Date(notification.fecha).toLocaleString("es-AR")}</time>
                    {notification.reclamoTitulo && <span className="block text-sm text-gray-600">{notification.reclamoTitulo}</span>}
                  </span>
                  {!notification.leido && <span className="cf-status" data-status="resolved">Sin leer</span>}
                </button>
              </li>
            ))}
          </ul>
        )}
        {loading && <LoadingState label="Cargando notificaciones…" />}
        {error && (
          <div role="alert">
            <EmptyState title="No pudimos cargar las notificaciones" action={<Button onClick={() => loadNotifications(failedPage)}>Reintentar</Button>} />
          </div>
        )}
        {!loading && !error && notifications.length === 0 && <EmptyState icon={Bell} title="No hay notificaciones" description="Cuando tengas novedades, van a aparecer acá." />}
      </section>
      {hasMore && !loading && !error && notifications.length > 0 && (
        <div className="mt-4 text-center"><Button variant="secondary" onClick={() => loadNotifications(page + 1)}>Cargar más</Button></div>
      )}
      {selected && (
        <Dialog title={selected.titulo} onClose={() => setSelected(null)}>
          <p>{selected.mensaje}</p>
          <time className="mt-3 block text-sm text-gray-600" dateTime={selected.fecha}>{new Date(selected.fecha).toLocaleString("es-AR")}</time>
        </Dialog>
      )}
      {confirmClear && (
        <Dialog title="Limpiar notificaciones" onClose={() => { if (!updating) setConfirmClear(false); }}>
          <p>Se eliminarán todas las notificaciones de tu bandeja.</p>
          <div className="cf-actions mt-5">
            <Button autoFocus variant="secondary" disabled={updating} onClick={() => setConfirmClear(false)}>Cancelar</Button>
            <Button variant="danger" loading={updating} onClick={clearAll}>Eliminar notificaciones</Button>
          </div>
        </Dialog>
      )}
    </div>
  );
}
