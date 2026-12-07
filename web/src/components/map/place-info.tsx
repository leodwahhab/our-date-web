"use client";

import { usePlaceInfo, type ProviderPlace } from "@/lib/places";
import { Icon } from "./icons";

function formatCount(count: number): string {
  return new Intl.NumberFormat("en", { notation: "compact", maximumFractionDigits: 1 }).format(count);
}

/** "4.6 ★ (1.2K)" with a full sentence for screen readers. */
export function Rating({ rating, count }: { rating: number; count?: number | null }) {
  const label = `Rated ${rating.toFixed(1)} out of 5${count ? ` from ${count} reviews` : ""}`;
  return (
    <p className="flex items-center gap-1 text-sm font-semibold" aria-label={label}>
      <span aria-hidden="true">{rating.toFixed(1)}</span>
      <Icon name="star" size={14} filled className="text-highlight" />
      {count ? (
        <span className="font-normal text-muted" aria-hidden="true">
          ({formatCount(count)})
        </span>
      ) : null}
    </p>
  );
}

/**
 * What only Google knows about a place: a photo (with its author's credit), the rating, website
 * and hours. Looked up when the sheet opens; nothing shows for other providers or while it loads.
 * Google's attribution sits under it, as its terms require next to its data.
 */
export function PlaceInfoSection({ place }: { place: ProviderPlace }) {
  const info = usePlaceInfo(place);
  if (place.provider !== "google") return null;
  if (info.isPending) {
    return <div className="h-40 animate-pulse rounded-card bg-raised" aria-hidden="true" />;
  }
  if (info.isError || !info.data) return null;
  const { photo, rating, ratingCount, website, openingHours } = info.data;

  return (
    <section aria-label="About this place" className="flex flex-col gap-2">
      {photo && (
        <figure className="flex flex-col gap-1">
          {/* A short-lived Google URL: next/image can't optimise it in a static export. */}
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            src={photo.url}
            alt={`Photo of ${place.name}`}
            className="h-40 w-full rounded-card object-cover"
            loading="lazy"
            referrerPolicy="no-referrer"
          />
          {photo.authors.length > 0 && (
            <figcaption className="text-xs text-muted">
              Photo:{" "}
              {photo.authors.map((author, i) => (
                <span key={`${author.displayName}-${i}`}>
                  {i > 0 && ", "}
                  {author.uri ? (
                    <a href={author.uri} target="_blank" rel="noopener noreferrer" className="underline">
                      {author.displayName}
                    </a>
                  ) : (
                    author.displayName
                  )}
                </span>
              ))}
            </figcaption>
          )}
        </figure>
      )}
      {rating != null && <Rating rating={rating} count={ratingCount} />}
      {openingHours && (
        <details className="text-sm">
          <summary className="cursor-pointer font-semibold">Opening hours</summary>
          <ul className="mt-1 text-muted">
            {openingHours.split("; ").map((line) => (
              <li key={line}>{line}</li>
            ))}
          </ul>
        </details>
      )}
      {website && (
        <a
          href={website}
          target="_blank"
          rel="noopener noreferrer"
          className="self-start text-sm font-semibold underline"
        >
          Website
        </a>
      )}
      <p className="text-xs text-muted">Place data © Google</p>
    </section>
  );
}
