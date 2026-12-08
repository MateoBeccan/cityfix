import Button from "../Button";

const statuses = ["Pendiente", "En Proceso", "Resuelto", "Rechazado"];

export default function QuickFilters({ filters, onChange, onReset, categories }) {
  return (
    <fieldset className="cf-panel cf-filterbar" aria-label="Filtrar reclamos">
      <div>
        <label htmlFor="feed-status">Estado</label>
        <select id="feed-status" value={filters.estado} onChange={(event) => onChange("estado", event.target.value)}>
          <option value="">Todos los estados</option>
          {statuses.map((status) => <option key={status} value={status}>{status}</option>)}
        </select>
      </div>
      <div>
        <label htmlFor="feed-category">Categoría</label>
        <select id="feed-category" value={filters.categoria} onChange={(event) => onChange("categoria", event.target.value)}>
          <option value="">Todas las categorías</option>
          {categories.map((name) => <option key={name} value={name}>{name}</option>)}
        </select>
      </div>
      {onReset && <Button variant="secondary" onClick={onReset}>Limpiar filtros</Button>}
    </fieldset>
  );
}
