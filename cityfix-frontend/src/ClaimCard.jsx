import { useId, useState } from "react";
import api, { apiErrorMessage } from "./axios";
import Button from "./Button";
import { useAuth } from "./AuthContext";
import { useToast } from "./ToastProvider";
import { Heart, MessageCircle, Send } from "lucide-react";
import { motion as Motion, AnimatePresence } from "framer-motion";

import ClaimSummary from "./components/ClaimSummary";
import Dialog from "./components/Dialog";

const ClaimCard = ({ claim }) => {
  const commentsId = useId();
  const { token, user } = useAuth();
  const { showToast } = useToast();

  // Estados
  const [likes, setLikes] = useState(claim.likes || 0);
  const [liked, setLiked] = useState(claim.likedByUser || false);

  const [comments, setComments] = useState([]);
  const [commentCount, setCommentCount] = useState(claim.comentarios || 0);
  const [newComment, setNewComment] = useState("");
  const [showComments, setShowComments] = useState(false);
  const [loadingComments, setLoadingComments] = useState(false);
  const [commentsError, setCommentsError] = useState(false);
  const [updatingLike, setUpdatingLike] = useState(false);

  const [editingCommentId, setEditingCommentId] = useState(null);
  const [editingText, setEditingText] = useState("");
  const [confirmDeleteId, setConfirmDeleteId] = useState(null);

  // ❤️ LIKE
  const handleLike = async () => {
    if (!token) return showToast("Iniciá sesión para indicar que te gusta.", "warning");
    if (updatingLike) return;
    setUpdatingLike(true);

    try {
      await api.post(`/api/claims/${claim.id}/like`);
      setLiked((prev) => !prev);
      setLikes((prev) => (liked ? prev - 1 : prev + 1));
    } catch (error) {
      showToast(apiErrorMessage(error, "No pudimos actualizar tu reacción."), "error");
    } finally {
      setUpdatingLike(false);
    }
  };

  // 💬 Cargar comentarios
  const fetchComments = async () => {
    if (loadingComments) return;
    setLoadingComments(true);
    setCommentsError(false);

    try {
      const res = await api.get(`/api/claims/${claim.id}/comments`);
      setComments(res.data);
      setCommentCount(res.data.length);
    } catch {
      setCommentsError(true);
    } finally {
      setLoadingComments(false);
    }
  };

  // ✏ Enviar comentario
  const handleCommentSubmit = async (e) => {
    e.preventDefault();

    if (!token) return showToast("Debes iniciar sesión", "warning");
    if (!newComment.trim()) return showToast("El comentario está vacío", "warning");

    try {
      await api.post(`/api/claims/${claim.id}/comments`, { texto: newComment });
      setNewComment("");
      fetchComments();
      showToast("Comentario publicado", "success");
    } catch (error) {
      showToast(apiErrorMessage(error, "Error al enviar comentario"), "error");
    }
  };

  // ✏ Guardar edición
  const saveEditedComment = async () => {
    if (!editingText.trim()) return showToast("No puede estar vacío");

    try {
      await api.put(`/api/comments/${editingCommentId}`, { texto: editingText });
      setEditingCommentId(null);
      setEditingText("");
      fetchComments();
      showToast("Comentario editado", "success");
    } catch (error) {
      showToast(apiErrorMessage(error, "Error al editar comentario"), "error");
    }
  };

  // 🗑 Eliminar comentario
  const deleteComment = async () => {
    try {
      await api.delete(`/api/comments/${confirmDeleteId}`);
      setConfirmDeleteId(null);
      fetchComments();
      showToast("Comentario eliminado", "success");
    } catch (error) {
      showToast(apiErrorMessage(error, "No se pudo eliminar el comentario"), "error");
    }
  };

  // Datos seguros
  const estado = claim.estado?.nombre || claim.estado || "Sin estado";
  const categoria = claim.categoria?.nombre || claim.categoria || "Sin categoría";
  const usuario = claim.usuario?.nombre || claim.usuarioNombre || "Anónimo";

  return (
    <article className="cf-panel cf-claim-card">
      <ClaimSummary title={claim.titulo} description={claim.descripcion} location={claim.ubicacion}
        status={estado} category={categoria} author={usuario} createdAt={claim.fechaCreacion} />
      {claim.imagenUrl && (
        <a href={claim.imagenUrl} target="_blank" rel="noopener noreferrer" className="cf-claim-image" aria-label="Abrir imagen del reclamo en otra pestaña">
          <img src={claim.imagenUrl} alt={claim.titulo} loading="lazy" />
        </a>
      )}
      <div className="flex flex-wrap items-center gap-2 border-t border-gray-200 px-3 py-1.5">
        <button type="button" className="cf-claim-action" onClick={handleLike} disabled={updatingLike} aria-pressed={liked}>
          <Heart size={17} fill={liked ? "currentColor" : "none"} aria-hidden="true" /> Me gusta ({likes})
        </button>
        <button type="button" className="cf-claim-action" onClick={() => { setShowComments(!showComments); if (!showComments) fetchComments(); }} aria-expanded={showComments} aria-controls={showComments ? commentsId : undefined}>
          <MessageCircle size={17} aria-hidden="true" /> Comentarios ({commentCount})
        </button>
      </div>

      {/* COMMENTS SECTION */}
      <AnimatePresence>
        {showComments && (
          <Motion.div
            id={commentsId} className="border-t border-gray-200"
            initial={{ opacity: 0, height: 0 }}
            animate={{ opacity: 1, height: 'auto' }}
            exit={{ opacity: 0, height: 0 }}
            transition={{ duration: 0.3 }}
          >
            {/* COMMENTS LIST */}
            <div className="px-4 py-3 max-h-96 overflow-y-auto">
              {loadingComments ? (
                <div role="status" className="flex items-center justify-center py-4">
                  <div className="animate-spin rounded-full h-6 w-6 border-b-2 border-blue-600"></div>
                  <span className="ml-2 text-sm text-gray-500">Cargando comentarios...</span>
                </div>
              ) : commentsError ? (
                <div className="cf-error" role="alert">
                  <p>No pudimos cargar los comentarios.</p>
                  <Button variant="secondary" className="mt-2" onClick={fetchComments}>Reintentar</Button>
                </div>
              ) : comments.length === 0 ? (
                <div className="text-center py-6">
                  <MessageCircle className="w-8 h-8 text-gray-300 mx-auto mb-2" />
                  <p className="text-sm text-gray-500">Sé el primero en comentar</p>
                </div>
              ) : (
                <div className="space-y-3">
                  {comments.map((c) => (
                    <Motion.div
                      key={c.id}
                      className="flex gap-3"
                      initial={{ opacity: 0, x: -20 }}
                      animate={{ opacity: 1, x: 0 }}
                    >
                      {/* COMMENT AVATAR */}
                      <div className="cf-avatar">
                        {c.usuarioNombre?.[0]?.toUpperCase()}
                      </div>

                      {/* COMMENT CONTENT */}
                      <div className="flex-1 min-w-0">
                        {editingCommentId === c.id ? (
                          <div className="space-y-2">
                            <textarea aria-label="Editar comentario"
                              value={editingText}
                              onChange={(e) => setEditingText(e.target.value)}
                              className="w-full border border-gray-300 rounded-lg px-3 py-2 text-sm resize-none focus:ring-2 focus:ring-blue-500 focus:border-transparent"
                              rows={2}
                            />
                            <div className="flex gap-2">
                              <button
                                onClick={saveEditedComment}
                                className="cf-button cf-button--sm"
                              >
                                Guardar
                              </button>
                              <button
                                onClick={() => {
                                  setEditingCommentId(null);
                                  setEditingText("");
                                }}
                                className="cf-button cf-button--sm cf-button--secondary"
                              >
                                Cancelar
                              </button>
                            </div>
                          </div>
                        ) : (
                          <div className="bg-gray-50 rounded-lg px-3 py-2">
                            <div className="flex items-center gap-2 mb-1">
                              <span className="font-semibold text-sm text-gray-900">{c.usuarioNombre}</span>
                              <span className="text-xs text-gray-500">
                                {new Date(c.fechaCreacion).toLocaleDateString('es-ES', {
                                  month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
                                })}
                              </span>
                            </div>
                            <p className="text-sm text-gray-700 leading-relaxed">{c.texto}</p>
                            
                            {(user?.id === c.usuarioId || user?.role === "ADMIN") && (
                              <div className="flex gap-3 mt-2">
                                <button
                                  onClick={() => {
                                    setEditingCommentId(c.id);
                                    setEditingText(c.texto);
                                  }}
                                  className="text-xs text-blue-600 hover:text-blue-800 font-medium"
                                >
                                  Editar
                                </button>
                                <button
                                  onClick={() => setConfirmDeleteId(c.id)}
                                  className="text-xs text-red-600 hover:text-red-800 font-medium"
                                >
                                  Eliminar
                                </button>
                              </div>
                            )}
                          </div>
                        )}
                      </div>
                    </Motion.div>
                  ))}
                </div>
              )}
            </div>

            {/* ADD COMMENT */}
            {token && (
              <div className="px-4 py-3 border-t border-gray-100 bg-gray-50">
                <form onSubmit={handleCommentSubmit} className="flex gap-3">
                  <div className="cf-avatar">
                    {user?.nombre?.[0]?.toUpperCase()}
                  </div>
                  <div className="flex-1 flex gap-2">
                    <input
                      type="text"
                      aria-label="Escribí un comentario" className="flex-1 min-w-0 border border-gray-300 rounded-lg px-3 py-2 text-sm focus:ring-2 focus:ring-blue-500 focus:border-transparent transition"
                      placeholder="Escribe un comentario..."
                      value={newComment}
                      onChange={(e) => setNewComment(e.target.value)}
                    />
                    <Motion.button
                      type="submit"
                      aria-label="Enviar comentario" className="cf-button"
                      disabled={!newComment.trim()}
                      whileTap={{ scale: 0.95 }}
                    >
                      <Send className="w-4 h-4" />
                    </Motion.button>
                  </div>
                </form>
              </div>
            )}
          </Motion.div>
        )}
      </AnimatePresence>

      {confirmDeleteId && (
        <Dialog title="Eliminar comentario" onClose={() => setConfirmDeleteId(null)}>
          <p className="text-gray-600">El comentario se va a eliminar de forma permanente.</p>
          <div className="cf-actions mt-5">
            <Button variant="secondary" autoFocus onClick={() => setConfirmDeleteId(null)}>Cancelar</Button>
            <Button variant="danger" onClick={deleteComment}>Eliminar</Button>
          </div>
        </Dialog>
      )}
    </article>
  );
};

export default ClaimCard;
