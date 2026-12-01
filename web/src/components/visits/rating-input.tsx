"use client";

import { useId } from "react";
import { Icon } from "@/components/map/icons";

export const RATINGS = [1, 2, 3, 4, 5] as const;

export function ratingLabel(rating: number): string {
  return `${rating} ${rating === 1 ? "star" : "stars"}`;
}

type RatingInputProps = {
  value: number | null;
  onChange: (value: number | null) => void;
  legend?: string;
  disabled?: boolean;
};

/**
 * A 1 to 5 rating as a native radio group (arrow keys move between stars), plus "No rating".
 * Stars up to the choice are filled (shape, not only color) and the choice is spelled out.
 */
export function RatingInput({ value, onChange, legend = "How was it?", disabled }: RatingInputProps) {
  const name = useId();
  return (
    <fieldset disabled={disabled} className="flex flex-col gap-2">
      <legend className="mb-2 font-semibold">{legend}</legend>
      <div className="flex flex-wrap items-center gap-1">
        {RATINGS.map((r) => {
          const on = value !== null && r <= value;
          return (
            <label key={r} className="cursor-pointer">
              <input
                type="radio"
                name={name}
                value={r}
                checked={value === r}
                onChange={() => onChange(r)}
                className="peer sr-only"
              />
              <span className="sr-only">{ratingLabel(r)}</span>
              <span
                aria-hidden="true"
                className={`flex h-11 w-11 items-center justify-center rounded-full transition-colors duration-150 peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-highlight hover:bg-raised ${
                  on ? "text-highlight" : "text-muted"
                }`}
              >
                <Icon name="star" size={26} filled={on} />
              </span>
            </label>
          );
        })}
        <label className="ml-1 cursor-pointer">
          <input
            type="radio"
            name={name}
            value=""
            checked={value === null}
            onChange={() => onChange(null)}
            className="peer sr-only"
          />
          <span className="rounded-full px-3 py-2 text-sm font-semibold text-muted peer-checked:bg-raised peer-checked:text-foreground peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-focus-visible:outline-highlight">
            No rating
          </span>
        </label>
      </div>
      <p className="text-sm text-muted" aria-live="polite">
        {value === null ? "Not rated" : `${value} of 5`}
      </p>
    </fieldset>
  );
}

/** A read-only rating: filled stars plus an accessible "4 of 5 stars". */
export function RatingStars({ rating, size = 16 }: { rating: number; size?: number }) {
  return (
    <span className="inline-flex items-center gap-0.5" role="img" aria-label={`${rating} of 5 stars`}>
      {RATINGS.map((r) => (
        <Icon
          key={r}
          name="star"
          size={size}
          filled={r <= rating}
          className={r <= rating ? "text-highlight" : "text-muted"}
        />
      ))}
    </span>
  );
}
