import Button from "../Button";

export const LIST_PAGE_SIZE = 100;

export default function ListPagination({ page, rows, onPageChange }) {
  const hasNext = rows === LIST_PAGE_SIZE && page < 1000;
  if (page === 0 && !hasNext) return null;

  return (
    <nav aria-label="Paginación" className="mt-4 flex items-center gap-3">
      <Button type="button" variant="secondary" disabled={page === 0} onClick={() => onPageChange(page - 1)}>Anterior</Button>
      <span aria-live="polite">Página {page + 1}</span>
      <Button type="button" variant="secondary" disabled={!hasNext} onClick={() => onPageChange(page + 1)}>Siguiente</Button>
    </nav>
  );
}
