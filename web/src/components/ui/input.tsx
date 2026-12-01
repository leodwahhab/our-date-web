import type { ComponentProps } from "react";
import { cn } from "@/lib/cn";

const FIELD =
  "rounded-card bg-raised px-4 text-foreground placeholder:text-muted transition-colors duration-150 hover:bg-raised-hover disabled:opacity-50";

/** Text input. Always pair it with a `<Label>` (or an `aria-label`). */
export function Input({ className, ...props }: ComponentProps<"input">) {
  return <input className={cn(FIELD, "h-11", className)} {...props} />;
}

export function Textarea({ className, ...props }: ComponentProps<"textarea">) {
  return <textarea className={cn(FIELD, "resize-y py-2", className)} {...props} />;
}

export function Select({ className, ...props }: ComponentProps<"select">) {
  return <select className={cn(FIELD, "h-11 px-3 font-semibold", className)} {...props} />;
}

export function Label({ className, ...props }: ComponentProps<"label">) {
  return <label className={cn("text-sm font-semibold", className)} {...props} />;
}
