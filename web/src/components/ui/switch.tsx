import type { ReactNode } from "react";
import { cn } from "@/lib/cn";

type SwitchProps = {
  checked: boolean;
  onCheckedChange: (checked: boolean) => void;
  /** Visible label; the whole row toggles. */
  children: ReactNode;
  disabled?: boolean;
  className?: string;
};

/**
 * An on/off switch: a native checkbox with `role="switch"`, so keyboard and screen readers work
 * as usual. On shows the brand red plus the knob moving right (not color alone).
 */
export function Switch({ checked, onCheckedChange, children, disabled, className }: SwitchProps) {
  return (
    <label className={cn("flex cursor-pointer items-center justify-between gap-3", className)}>
      <span className="font-semibold">{children}</span>
      <input
        type="checkbox"
        role="switch"
        checked={checked}
        disabled={disabled}
        onChange={(e) => onCheckedChange(e.target.checked)}
        className="peer sr-only"
      />
      <span
        aria-hidden="true"
        className={cn(
          "relative h-7 w-12 shrink-0 rounded-full transition-colors duration-150 peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-highlight peer-disabled:opacity-50",
          checked ? "bg-brand" : "bg-raised-hover",
        )}
      >
        <span
          className={cn(
            "absolute top-1 h-5 w-5 rounded-full shadow-soft transition-transform duration-150",
            "bg-foreground", checked ? "translate-x-6" : "translate-x-1",
          )}
        />
      </span>
    </label>
  );
}
