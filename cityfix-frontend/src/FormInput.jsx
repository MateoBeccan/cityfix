import { useId } from "react";

export default function FormInput({ label, error, required = false, className = "", id, ...props }) {
  const generatedId = useId();
  const fieldId = id || generatedId;
  const errorId = `${fieldId}-error`;
  const description = [props["aria-describedby"], error && errorId].filter(Boolean).join(" ");
  return (
    <div className="space-y-1.5">
      {label && (
        <label htmlFor={fieldId} className="block text-sm font-bold">
          {label}{required && <span aria-hidden="true"> *</span>}
        </label>
      )}
      <input
        {...props}
        id={fieldId}
        required={required || undefined}
        aria-invalid={error ? true : props["aria-invalid"]}
        aria-describedby={description || undefined}
        className={`block w-full rounded-lg border bg-white px-3 py-2 min-h-11 ${error ? "border-red-700" : "border-[#82968c]"} ${className}`}
      />
      {error && <p id={errorId} className="text-sm text-red-800">{error}</p>}
    </div>
  );
}
