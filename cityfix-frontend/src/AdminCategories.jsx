import { useState, useEffect } from "react";
import { motion as Motion } from "framer-motion";
import api from "./axios";
import Button from "./Button";
import FormInput from "./FormInput";
import Alert from "./Alert";
import { LoadingState } from "./components/Workspace";

const AdminCategories = () => {
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [showForm, setShowForm] = useState(false);
  const [editingCategory, setEditingCategory] = useState(null);
  const [formData, setFormData] = useState({ nombre: "", descripcion: "" });
  const [alert, setAlert] = useState(null);

  useEffect(() => {
    fetchCategories();
  }, []);

  const fetchCategories = async () => {
    try {
      const response = await api.get("/api/categories");
      setCategories(response.data);
    } catch {
      setAlert({ type: "error", message: "Error al cargar categorías" });
    } finally {
      setLoading(false);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    try {
      if (editingCategory) {
        await api.put(`/api/categories/${editingCategory.id}`, formData);
        setAlert({
          type: "success",
          message: "Categoría actualizada correctamente",
        });
      } else {
        await api.post("/api/categories", formData);
        setAlert({ type: "success", message: "Categoría creada correctamente" });
      }
      resetForm();
      fetchCategories();
    } catch (error) {
      setAlert({
        type: "error",
        message:
          error.response?.data?.message || "Error al guardar la categoría",
      });
    }
  };

  const handleEdit = (category) => {
    setEditingCategory(category);
    setFormData({
      nombre: category.nombre,
      descripcion: category.descripcion || "",
    });
    setShowForm(true);
  };

  const handleDelete = async (categoryId) => {
    if (!window.confirm("¿Eliminar esta categoría?")) return;
    try {
      await api.delete(`/api/categories/${categoryId}`);
      setAlert({
        type: "success",
        message: "Categoría eliminada correctamente",
      });
      fetchCategories();
    } catch {
      setAlert({ type: "error", message: "Error al eliminar categoría" });
    }
  };

  const resetForm = () => {
    setFormData({ nombre: "", descripcion: "" });
    setEditingCategory(null);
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
          <h1>
            Gestión de Categorías
          </h1>
          <p className="text-gray-600">
            Administra las categorías de reclamos del sistema
          </p>
        </div>
        <Motion.button
          onClick={() => setShowForm(true)}
          whileHover={{ scale: 1.05 }}
          whileTap={{ scale: 0.95 }}
          className="cf-button"
        >
          Nueva Categoría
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
            {editingCategory ? "Editar Categoría" : "Nueva Categoría"}
          </h2>
          <form onSubmit={handleSubmit} className="space-y-4">
            <FormInput
              label="Nombre"
              value={formData.nombre}
              onChange={(e) =>
                setFormData({ ...formData, nombre: e.target.value })
              }
              required
              placeholder="Ej: Alumbrado Público"
            />
            <div>
              <label htmlFor="admin-category-description" className="block text-sm font-medium text-gray-700 mb-1">
                Descripción
              </label>
              <textarea
                id="admin-category-description" value={formData.descripcion}
                onChange={(e) =>
                  setFormData({ ...formData, descripcion: e.target.value })
                }
                rows={3}
                className="w-full border border-gray-300 rounded-xl px-3 py-2 focus:ring-2 focus:ring-blue-500 focus:outline-none transition-all"
                placeholder="Descripción de la categoría..."
              />
            </div>
            <div className="flex gap-3 justify-end">
              <Button type="submit">Guardar</Button>
              <Button
                type="button"
                variant="secondary"
                onClick={resetForm}
              >
                Cancelar
              </Button>
            </div>
          </form>
        </Motion.div>
      )}

      {/* 🗂️ Listado de Categorías */}
      <Motion.div
        className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6"
        initial={{ opacity: 0 }}
        animate={{ opacity: 1 }}
        transition={{ delay: 0.2 }}
      >
        {categories.map((category, i) => (
          <Motion.div
            key={category.id}
            className="cf-panel p-4 sm:p-5"
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: i * 0.05 }}
          >
            <div className="flex items-start justify-between mb-3">
              <div className="flex items-center gap-2">
                <span className="text-2xl">🏷️</span>
                <h3 className="font-semibold text-gray-900 text-lg">
                  {category.nombre}
                </h3>
              </div>
              <span className="text-xs text-gray-500">ID: {category.id}</span>
            </div>
            {category.descripcion ? (
              <p className="text-sm text-gray-600 mb-4">
                {category.descripcion}
              </p>
            ) : (
              <p className="text-sm italic text-gray-400 mb-4">
                Sin descripción
              </p>
            )}
            <div className="flex gap-2">
              <Button size="sm" variant="secondary" onClick={() => handleEdit(category)}>
                Editar
              </Button>
              <Button size="sm" variant="danger" onClick={() => handleDelete(category.id)}>
                Eliminar
              </Button>
            </div>
          </Motion.div>
        ))}
      </Motion.div>

      {categories.length === 0 && (
        <Motion.div
          className="cf-panel cf-empty"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
        >
          <div className="text-4xl mb-4">🏷️</div>
          <h3 className="text-lg font-semibold text-gray-900 mb-2">
            No hay categorías
          </h3>
          <p className="text-gray-600 mb-4">
            Comienza creando la primera categoría
          </p>
          <Button onClick={() => setShowForm(true)}>Crear Categoría</Button>
        </Motion.div>
      )}
    </Motion.div>
  );
};

export default AdminCategories;
