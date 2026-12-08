import { CheckCircle2, CircleAlert, Info, X } from "lucide-react";

const variants = {
  success: { style: "bg-green-50 border-green-200 text-green-800", icon: CheckCircle2 },
  error: { style: "bg-red-50 border-red-200 text-red-800", icon: CircleAlert },
  warning: { style: "bg-amber-50 border-amber-200 text-amber-900", icon: CircleAlert },
  info: { style: "bg-gray-50 border-gray-200 text-gray-800", icon: Info },
};

export default function Alert({ type = "info", title, message, onClose, className = "" }) {
  const { icon: Icon, style } = variants[type] || variants.info;
  return (
    <div className={`flex items-start gap-3 rounded-lg border p-3 ${style} ${className}`}>
      <Icon size={20} aria-hidden="true" className="mt-0.5 shrink-0" />
      <div className="flex-1" role={type === "error" ? "alert" : "status"}>
        {title && <p className="font-bold">{title}</p>}
        {message && <p>{message}</p>}
      </div>
      {onClose && <button type="button" className="cf-icon-button -my-2" onClick={onClose} aria-label="Cerrar aviso"><X size={18} aria-hidden="true" /></button>}
    </div>
  );
}
