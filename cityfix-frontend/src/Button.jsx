import { LoaderCircle } from "lucide-react";

export default function Button({ children, variant = "primary", size = "md", loading = false, disabled = false, className = "", type = "button", ...props }) {
  return (
    <button
      type={type}
      className={`cf-button cf-button--${variant} cf-button--${size} ${className}`}
      disabled={disabled || loading}
      aria-busy={loading || undefined}
      {...props}
    >
      {loading && <LoaderCircle size={17} className="animate-spin" aria-hidden="true" />}
      {children}
    </button>
  );
}
