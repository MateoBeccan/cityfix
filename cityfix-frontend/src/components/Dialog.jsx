import { useEffect, useId, useRef } from "react";
import { X } from "lucide-react";

export default function Dialog({ title, onClose, children, className = "" }) {
  const dialogRef = useRef(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = dialogRef.current;
    dialog.showModal();
    return () => dialog.close();
  }, []);

  return (
    <dialog
      ref={dialogRef}
      className={`cf-dialog ${className}`}
      aria-labelledby={titleId}
      onCancel={(event) => { event.preventDefault(); onClose(); }}
      onClick={(event) => { if (event.target === event.currentTarget) onClose(); }}
    >
      <div className="cf-dialog-content">
        <header className="cf-dialog-heading">
          <h2 id={titleId}>{title}</h2>
          <button type="button" className="cf-icon-button" aria-label="Cerrar" onClick={onClose}><X size={21} aria-hidden="true" /></button>
        </header>
        {children}
      </div>
    </dialog>
  );
}
