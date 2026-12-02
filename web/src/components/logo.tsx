import { cn } from "@/lib/cn";
import { withBasePath } from "@/lib/routes";

type LogoProps = {
  /** `full`: heart-pin with the "OurDate" wordmark. `mark`: the heart-pin and route alone. */
  variant?: "full" | "mark";
  /** Rendered height in px; the width follows the artwork. */
  height?: number;
  className?: string;
  /** Alt text. Pass "" when a visible "OurDate" label sits next to it. */
  alt?: string;
};

const ART = {
  full: { src: "/brand/logo.svg", ratio: 268 / 72 },
  mark: { src: "/brand/mark.svg", ratio: 1 },
} as const;

/** The OurDate logo (transparent SVG, made for the dark theme; source: logo.jpg). */
export function Logo({ variant = "full", height = 32, className, alt = "OurDate" }: LogoProps) {
  const art = ART[variant];
  return (
    // A static SVG: nothing for next/image to optimize.
    // eslint-disable-next-line @next/next/no-img-element
    <img
      src={withBasePath(art.src)}
      alt={alt}
      width={Math.round(height * art.ratio)}
      height={height}
      className={cn("block shrink-0 select-none", className)}
      draggable={false}
    />
  );
}
