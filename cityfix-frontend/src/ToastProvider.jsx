import { createContext, useContext, useEffect, useState } from "react";
import { CheckCircle2, CircleAlert, Info, X } from "lucide-react";

const ToastContext = createContext();

// eslint-disable-next-line react-refresh/only-export-components
export const useToast = () => useContext(ToastContext);

export function ToastProvider({ children }) {
  const [message, setMessage] = useState(null);
  const showToast = (text, type = "info") => setMessage({ text, type });

  useEffect(() => {
    if (!message) return;
    const timeout = setTimeout(() => setMessage(null), 6000);
    return () => clearTimeout(timeout);
  }, [message]);

  const Icon = message?.type === "success" ? CheckCircle2 : message?.type === "info" ? Info : CircleAlert;

  return (
    <ToastContext.Provider value={{ showToast }}>
      {children}
      {message && (
        <div className="cf-toast" data-type={message.type}>
          <Icon size={20} aria-hidden="true" className="shrink-0" />
          <span className="flex-1" role={message.type === "error" ? "alert" : "status"}>{message.text}</span>
          <button type="button" aria-label="Cerrar aviso" onClick={() => setMessage(null)}><X size={18} aria-hidden="true" /></button>
        </div>
      )}
    </ToastContext.Provider>
  );
}
