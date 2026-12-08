import { useState, useEffect } from "react";
import { motion as Motion } from "framer-motion";
import api from "./axios";
import Button from "./Button";
import FormInput from "./FormInput";
import Alert from "./Alert";
import { LoadingState } from "./components/Workspace";
import StatusBadge from "./StatusBadge";

const AdminStatuses = () => {
  const [statuses, setStatuses] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [editingStatus, setEditingStatus] = useState(null);
  const [formData, setFormData] = useState({ nombre: "", descripcion: "" });
  const [alert, setAlert] = useState(null);

  useEffect(() => {
    fetchStatuses();
  }, []);

  const fetchStatuses = async () => {
    try {
      const res = await api.get("/api/statuses");
      setStatuses(res.data);
    } catch {
      setAlert({ type: "error", message: "Error al cargar estados" });
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      if (editingStatus) {
        await api.put(`/api/statuses/${editingStatus.id}`, { nombre: formData.nombre });
        setAlert({ type: "success", message: "Estado actualizado correctamente" });
      } else {
        await api.post("/api/statuses", { nombre: formData.nombre });
        setAlert({ type: "success", message: "Estado creado correctamente" });
      }
      resetForm();
      fetchStatuses();
    } catch {
      setAlert({ type: "error", message: "Error al guardar estado" });
    }
  };

  const handleEdit = (s) => {
    setEditingStatus(s);
    setFormData({ nombre: s.nombre, descripcion: s.descripcion || "" });
    setShowForm(true);
  };

  const handleDelete = async (id) => {
    if (!window.confirm("¿Eliminar este estado?")) return;
    try {
      await api.delete(`/api/statuses/${id}`);
      setAlert({ type: "success", message: "Estado eliminado" });
      fetchStatuses();
    } catch {
      setAlert({ type: "error", message: "Error al eliminar estado" });
    }
  };

  const resetForm = () => {
    setFormData({ nombre: "", descripcion: "" });
    setEditingStatus(null);
    setShowForm(false);
  };

  if (loading) return <LoadingState label="Cargando datos de gestión…" />;

  return (
    <Motion.div
      className="space-y-6"
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      transition={{ duration: 0.6 }}
    >
      {/* 🔹 Header */}
      <Motion.div
        className="cf-page-heading"
        initial={{ y: -20, opacity: 0 }}
        animate={{ y: 0, opacity: 1 }}
      >
        <div>
          <h1>Gestión de Estados</h1>
          <p className="text-gray-600">Administra los estados de los reclamos</p>
        </div>
        <Motion.button
          onClick={() => setShowForm(true)}
          whileHover={{ scale: 1.05 }}
          whileTap={{ scale: 0.95 }}
          className="cf-button"
        >
          Nuevo Estado
        </Motion.button>
      </Motion.div>

      {alert && (
        <Alert
          type={alert.type}
          message={alert.message}
          onClose={() => setAlert(null)}
        />
      )}

      {/* 🧾 Formulario */}
      {showForm && (
        <Motion.div
          className="cf-panel p-4 sm:p-6"
          initial={{ opacity: 0, y: 20 }}
          animate={{ opacity: 1, y: 0 }}
          transition={{ duration: 0.4 }}
        >
          <h2 className="text-xl font-bold text-gray-900 mb-4">
            {editingStatus ? "Editar Estado" : "Nuevo Estado"}
          </h2>
          <form onSubmit={handleSubmit} className="space-y-4">
            <FormInput
              label="Nombre"
              value={formData.nombre}
              onChange={(e) => setFormData({ ...formData, nombre: e.target.value })}
              required
              placeholder="Ej: En Revisión"
            />
            <div>
              <label className="block text-sm font-medium text-gray-700 mb-1">
                Descripción
              </label>
              <textarea
                value={formData.descripcion}
                onChange={(e) =>
                  setFormData({ ...formData, descripcion: e.target.value })
                }
                rows={3}
                className="w-full border border-gray-300 rounded-xl px-3 py-2 focus:ring-2 focus:ring-blue-500 focus:outline-none transition-all"
                placeholder="Descripción del estado..."
              />
            </div>
            <div className="flex gap-3 justify-end">
              <Button type="submit">Guardar</Button>
              <Button type="button" variant="secondary" onClick={resetForm}>
                Cancelar
              </Button>
            </div>
          </form>
        </Motion.div>
      )}

      {/* 📋 Tabla */}
      <Motion.div
        className="cf-panel overflow-hidden"
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        transition={{ delay: 0.2 }}
      >
        <div className="cf-table-scroll" role="region" aria-label="Resultados de gestión" tabIndex={0}>
          <table className="w-full">
            <thead className="bg-blue-50">
              <tr>
                <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  Estado
                </th>
                <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  Descripción
                </th>
                <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  Vista Previa
                </th>
                <th scope="col" className="px-6 py-3 text-left text-xs font-semibold text-blue-800 uppercase">
                  Acciones
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-gray-200">
              {statuses.map((s) => (
                <Motion.tr
                  key={s.id}
                  initial={{ opacity: 0, y: 10 }}
                  animate={{ opacity: 1, y: 0 }}
                  transition={{ duration: 0.3 }}
                  className="hover:bg-blue-50 transition-colors"
                >
                  <td className="px-6 py-4 font-semibold text-gray-900">{s.nombre}</td>
                  <td className="px-6 py-4 text-gray-600">
                    {s.descripcion || "Sin descripción"}
                  </td>
                  <td className="px-6 py-4">
                    <StatusBadge status={s.nombre} />
                  </td>
                  <td className="px-6 py-4 flex gap-2">
                    <Button size="sm" variant="secondary" onClick={() => handleEdit(s)}>
                      Editar
                    </Button>
                    <Button size="sm" variant="danger" onClick={() => handleDelete(s.id)}>
                      Eliminar
                    </Button>
                  </td>
                </Motion.tr>
              ))}
            </tbody>
          </table>
        </div>
      </Motion.div>

      {statuses.length === 0 && (
        <Motion.div
          className="cf-panel cf-empty"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
        >
          <div className="text-4xl mb-4">⚡</div>
          <h3 className="text-lg font-semibold text-gray-900 mb-2">
            No hay estados
          </h3>
          <p className="text-gray-600 mb-4">Comienza creando el primer estado</p>
          <Button onClick={() => setShowForm(true)}>Crear Estado</Button>
        </Motion.div>
      )}
    </Motion.div>
  );
};

export default AdminStatuses;
