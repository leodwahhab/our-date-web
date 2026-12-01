"use client";

import { useRef, useState, type ReactNode } from "react";
import { useReportSheetFull } from "@/components/nav/chrome";

export type SnapPoint = "peek" | "half" | "full";

const ORDER: SnapPoint[] = ["peek", "half", "full"];

/** Visible height at each snap point (the sheet's own height is "full"). */
const PEEK_PX = 152;
const visibleHeight = (snap: SnapPoint, sheetHeight: number) =>
  snap === "peek" ? PEEK_PX : snap === "half" ? Math.min(sheetHeight, window.innerHeight * 0.5) : sheetHeight;

const OFFSET: Record<SnapPoint, string> = {
  peek: `calc(100% - ${PEEK_PX}px)`,
  half: "calc(100% - min(100%, 50dvh))",
  full: "0px",
};

const LABELS: Record<SnapPoint, string> = { peek: "small", half: "half", full: "full" };

type BottomSheetProps = {
  /** Accessible name of the sheet (e.g. the place name). */
  label: string;
  snap: SnapPoint;
  onSnapChange: (snap: SnapPoint) => void;
  onClose: () => void;
  children: ReactNode;
};

/**
 * The one sheet over the map (plan-ux section 4). Phones: a bottom sheet with three snap points
 * (drag the handle, or focus it and use the arrow keys / Enter). Desktop (≥1024px): a 400px left
 * panel. Escape closes it.
 */
export function BottomSheet({ label, snap, onSnapChange, onClose, children }: BottomSheetProps) {
  const sheet = useRef<HTMLElement>(null);
  const drag = useRef<{ startY: number; pointerId: number } | null>(null);
  const [dragY, setDragY] = useState(0);
  const [dragging, setDragging] = useState(false);
  // The tab bar steps aside while the sheet is full (plan-ux section 4).
  useReportSheetFull(snap === "full");

  function move(direction: 1 | -1) {
    const next = ORDER[ORDER.indexOf(snap) + direction];
    if (next) onSnapChange(next);
    else if (direction === -1) onClose();
  }

  function endDrag(event: React.PointerEvent) {
    const state = drag.current;
    drag.current = null;
    setDragging(false);
    setDragY(0);
    if (!state || !sheet.current) return;
    const dy = event.clientY - state.startY;
    if (Math.abs(dy) < 6) {
      // A tap on the handle: grow (or go back to half from full).
      onSnapChange(snap === "full" ? "half" : ORDER[ORDER.indexOf(snap) + 1]);
      return;
    }
    const height = sheet.current.offsetHeight;
    const visible = visibleHeight(snap, height) - dy;
    if (visible < PEEK_PX * 0.6) {
      onClose();
      return;
    }
    const nearest = ORDER.reduce((best, s) =>
      Math.abs(visibleHeight(s, height) - visible) < Math.abs(visibleHeight(best, height) - visible) ? s : best,
    );
    onSnapChange(nearest);
  }

  return (
    <section
      ref={sheet}
      aria-label={label}
      onKeyDown={(e) => {
        if (e.key === "Escape") {
          e.stopPropagation();
          onClose();
        }
      }}
      style={{
        // Read by the translate-y utility below; desktop resets it.
        ["--sheet-offset" as string]: dragging ? `calc(${OFFSET[snap]} + ${dragY}px)` : OFFSET[snap],
      }}
      className={`pointer-events-auto absolute inset-x-0 bottom-0 z-20 flex h-[calc(100%-0.5rem)] translate-y-(--sheet-offset) flex-col rounded-t-sheet bg-surface shadow-sheet lg:inset-y-0 lg:right-auto lg:left-0 lg:h-full lg:w-[400px] lg:translate-y-0 lg:rounded-none lg:rounded-r-sheet ${
        dragging ? "" : "transition-[translate] duration-250 ease-spring"
      }`}
    >
      <div className="flex items-center justify-between px-2 pt-2 lg:hidden">
        <span className="w-11" />
        <button
          type="button"
          aria-label={`Resize sheet (now ${LABELS[snap]}). Arrow keys change its size.`}
          onPointerDown={(e) => {
            drag.current = { startY: e.clientY, pointerId: e.pointerId };
            e.currentTarget.setPointerCapture?.(e.pointerId);
            setDragging(true);
          }}
          onPointerMove={(e) => {
            if (drag.current) setDragY(Math.max(-2000, e.clientY - drag.current.startY));
          }}
          onPointerUp={endDrag}
          onPointerCancel={endDrag}
          onKeyDown={(e) => {
            if (e.key === "ArrowUp") {
              e.preventDefault();
              move(1);
            } else if (e.key === "ArrowDown") {
              e.preventDefault();
              move(-1);
            }
          }}
          // Pointer taps are handled in endDrag; this is for Enter / Space.
          onClick={(e) => {
            if (e.detail === 0) onSnapChange(snap === "full" ? "half" : ORDER[ORDER.indexOf(snap) + 1]);
          }}
          className="flex h-8 flex-1 touch-none items-center justify-center rounded-full"
        >
          <span className="h-1.5 w-10 rounded-full bg-raised-hover" />
        </button>
        <CloseButton onClose={onClose} />
      </div>
      <div className="hidden justify-end px-3 pt-3 lg:flex">
        <CloseButton onClose={onClose} />
      </div>
      <div className={`min-h-0 flex-1 px-5 pb-6 ${snap === "full" ? "overflow-y-auto" : "overflow-hidden lg:overflow-y-auto"}`}>
        {children}
      </div>
    </section>
  );
}

function CloseButton({ onClose }: { onClose: () => void }) {
  return (
    <button
      type="button"
      aria-label="Close"
      onClick={onClose}
      className="flex h-11 w-11 items-center justify-center rounded-full text-muted hover:bg-raised"
    >
      <svg viewBox="0 0 24 24" width={20} height={20} fill="none" stroke="currentColor" strokeWidth={2} strokeLinecap="round" aria-hidden="true">
        <path d="M6 6l12 12M18 6L6 18" />
      </svg>
    </button>
  );
}
