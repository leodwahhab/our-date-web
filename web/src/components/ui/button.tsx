import type { ComponentProps } from "react";
import { cn } from "@/lib/cn";

export type ButtonVariant =
  | "primary"
  | "secondary"
  | "ghost"
  | "light"
  | "destructive"
  | "destructive-outline"
  | "link";
export type ButtonSize = "sm" | "md" | "lg" | "icon" | "icon-sm";

const BASE =
  "inline-flex shrink-0 items-center justify-center gap-2 rounded-full font-bold whitespace-nowrap transition-[background-color,color,opacity,transform] duration-200 ease-out-soft select-none disabled:pointer-events-none disabled:opacity-50 active:scale-[0.98]";

const VARIANTS: Record<ButtonVariant, string> = {
  // Brand red with near-black text: white on #ef4444 is below AA.
  primary: "bg-brand font-extrabold text-brand-foreground hover:bg-[#f25f5f]",
  secondary: "bg-raised text-foreground hover:bg-raised-hover",
  ghost: "text-foreground hover:bg-raised",
  light: "bg-foreground text-background hover:bg-strong",
  // Destructive is a deeper red than the brand, and always carries a text label.
  destructive: "bg-danger text-danger-foreground hover:bg-[#a51919]",
  "destructive-outline": "text-danger-text shadow-[inset_0_0_0_1.5px_var(--danger-text)] hover:bg-danger/20",
  link: "h-auto rounded-md px-0 font-semibold text-highlight underline-offset-4 hover:underline active:scale-100",
};

const SIZES: Record<ButtonSize, string> = {
  sm: "h-9 px-4 text-sm",
  md: "h-11 px-5",
  lg: "h-12 px-6",
  icon: "h-11 w-11 p-0",
  "icon-sm": "h-9 w-9 p-0",
};

type VariantProps = { variant?: ButtonVariant; size?: ButtonSize; className?: string };

/** Class names for a button look, for links (`<Link className={buttonVariants(...)}>`) too. */
export function buttonVariants({ variant = "primary", size = "md", className }: VariantProps = {}) {
  return cn(BASE, SIZES[size], VARIANTS[variant], variant === "link" && "h-auto px-0 text-sm", className);
}

type ButtonProps = ComponentProps<"button"> & VariantProps;

/**
 * The app's button. Icon-only buttons (`size="icon"`) need an `aria-label`.
 * `type` defaults to "button" so a button never submits a form by accident.
 */
export function Button({ variant, size, className, type = "button", ...props }: ButtonProps) {
  return <button type={type} className={buttonVariants({ variant, size, className })} {...props} />;
}
