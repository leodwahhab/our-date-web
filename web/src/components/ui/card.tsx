import type { ComponentProps } from "react";
import { cn } from "@/lib/cn";

type CardProps = ComponentProps<"section"> & {
  /** `raised` sits on a surface (a card inside a card or the sheet). */
  tone?: "surface" | "raised";
};

/** A rounded surface with a soft shadow and no border (plan-ux section 3). */
export function Card({ tone = "surface", className, ...props }: CardProps) {
  return (
    <section
      className={cn(
        "rounded-card p-6",
        tone === "surface" ? "bg-surface shadow-soft" : "bg-raised",
        className,
      )}
      {...props}
    />
  );
}

export function CardTitle({ className, ...props }: ComponentProps<"h2">) {
  return <h2 className={cn("text-lg font-extrabold", className)} {...props} />;
}

export function CardDescription({ className, ...props }: ComponentProps<"p">) {
  return <p className={cn("mt-2 text-sm text-muted", className)} {...props} />;
}
