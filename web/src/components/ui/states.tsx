import type { ReactNode } from "react";
import { cn } from "@/lib/cn";
import { Button } from "./button";

type LoadingStateProps = {
  /** What is loading, for screen readers ("Loading our couple"). */
  label: string;
  /** Skeleton height (Tailwind class), roughly the size of what will appear. */
  height?: string;
  className?: string;
};

/** A soft skeleton while something loads. Announced politely, with its label. */
export function LoadingState({ label, height = "h-40", className }: LoadingStateProps) {
  return (
    <div role="status" aria-label={label} className={cn("animate-pulse rounded-card bg-surface", height, className)}>
      <span className="sr-only">{label}</span>
    </div>
  );
}

type ErrorStateProps = {
  /** What went wrong, in one short sentence ("We couldn't load your profile."). */
  title: string;
  /** Optional detail or what to do next. */
  description?: ReactNode;
  onRetry?: () => void;
  retryLabel?: string;
  /** Extra actions (links) next to "Try again". */
  actions?: ReactNode;
  className?: string;
};

/** Something failed: say what, and offer one way forward. */
export function ErrorState({ title, description, onRetry, retryLabel = "Try again", actions, className }: ErrorStateProps) {
  return (
    <section role="alert" className={cn("flex gap-3 rounded-card bg-surface p-6 shadow-soft", className)}>
      <span aria-hidden="true" className="mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-raised text-danger-text">
        <svg viewBox="0 0 24 24" width={18} height={18} fill="none" stroke="currentColor" strokeWidth={2.2} strokeLinecap="round">
          <path d="M12 7v6M12 17h.01" />
        </svg>
      </span>
      <div className="min-w-0 flex-1">
        <p className="font-bold">{title}</p>
        {description && <div className="mt-1 text-sm text-muted">{description}</div>}
        {(onRetry || actions) && (
          <div className="mt-4 flex flex-wrap gap-3">
            {onRetry && (
              <Button variant="secondary" size="sm" onClick={onRetry}>
                {retryLabel}
              </Button>
            )}
            {actions}
          </div>
        )}
      </div>
    </section>
  );
}

type EmptyStateProps = {
  /** A small decorative glyph (an `<Icon>` or SVG). */
  icon?: ReactNode;
  title: string;
  /** Always point at one next action (plan-ux flow 1). */
  description: ReactNode;
  action?: ReactNode;
  className?: string;
};

/** Nothing here yet, and the one thing to do next. */
export function EmptyState({ icon, title, description, action, className }: EmptyStateProps) {
  return (
    <div className={cn("flex flex-col items-center gap-2 rounded-card bg-surface px-6 py-8 text-center shadow-soft", className)}>
      {icon && (
        <span aria-hidden="true" className="mb-1 flex h-12 w-12 items-center justify-center rounded-full bg-raised text-highlight">
          {icon}
        </span>
      )}
      <p className="text-lg font-extrabold">{title}</p>
      <div className="max-w-xs text-sm text-muted">{description}</div>
      {action && <div className="mt-3">{action}</div>}
    </div>
  );
}
