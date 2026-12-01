"use client";

import { useEffect, useId, useState } from "react";
import type { LatLon } from "@/lib/map/geo";
import {
  categoryName,
  placeErrorMessage,
  providerKey,
  usePlaceSearch,
  type ProviderPlace,
} from "@/lib/places";
import { Icon, categoryIcon } from "./icons";

const DEBOUNCE_MS = 300;

function useDebounced<T>(value: T, delay: number): T {
  const [debounced, setDebounced] = useState(value);
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delay);
    return () => clearTimeout(timer);
  }, [value, delay]);
  return debounced;
}

type SearchPillProps = {
  /** Centre of the visible map, to rank nearby results first. */
  near: LatLon | null;
  onPick: (place: ProviderPlace) => void;
};

/** Floating search box with autocomplete (ARIA combobox). */
export function SearchPill({ near, onPick }: SearchPillProps) {
  const [text, setText] = useState("");
  const [open, setOpen] = useState(false);
  const [active, setActive] = useState(-1);
  const query = useDebounced(text, DEBOUNCE_MS);
  const search = usePlaceSearch(query, near);
  const results = search.data ?? [];
  const listId = useId();
  const showList = open && query.trim().length >= 2;

  function pick(place: ProviderPlace) {
    onPick(place);
    setText(place.name);
    setOpen(false);
    setActive(-1);
  }

  function onKeyDown(event: React.KeyboardEvent<HTMLInputElement>) {
    if (event.key === "ArrowDown" && results.length > 0) {
      event.preventDefault();
      setOpen(true);
      setActive((i) => (i + 1) % results.length);
    } else if (event.key === "ArrowUp" && results.length > 0) {
      event.preventDefault();
      setActive((i) => (i <= 0 ? results.length - 1 : i - 1));
    } else if (event.key === "Enter" && showList) {
      const target = results[active >= 0 ? active : 0];
      if (target) {
        event.preventDefault();
        pick(target);
      }
    } else if (event.key === "Escape") {
      if (open) setOpen(false);
      else setText("");
      setActive(-1);
    }
  }

  return (
    <div className="pointer-events-auto relative w-full">
      <div className="flex h-12 items-center gap-2 rounded-full bg-surface pr-1.5 pl-4 shadow-float transition-shadow duration-200 focus-within:shadow-[0_0_0_2px_var(--highlight),0_8px_24px_rgb(0_0_0/0.4)]">
        <Icon name="search" size={20} className="shrink-0 text-muted" />
        <input
          type="search"
          role="combobox"
          aria-label="Search places"
          aria-expanded={showList}
          aria-controls={listId}
          aria-autocomplete="list"
          aria-activedescendant={showList && active >= 0 ? `${listId}-${active}` : undefined}
          placeholder="Find a place for us"
          autoComplete="off"
          value={text}
          onChange={(e) => {
            setText(e.target.value);
            setOpen(true);
            setActive(-1);
          }}
          onFocus={() => setOpen(true)}
          onBlur={() => setOpen(false)}
          onKeyDown={onKeyDown}
          className="h-full min-w-0 flex-1 bg-transparent text-base outline-none placeholder:text-muted [&::-webkit-search-cancel-button]:hidden"
        />
        {text && (
          <button
            type="button"
            aria-label="Clear search"
            onClick={() => {
              setText("");
              setActive(-1);
            }}
            className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-muted hover:bg-raised"
          >
            <Icon name="close" size={18} />
          </button>
        )}
      </div>
      {showList && (
        <ul
          id={listId}
          role="listbox"
          aria-label="Search results"
          className="absolute inset-x-0 top-14 z-30 max-h-[60vh] overflow-y-auto rounded-card bg-surface py-2 shadow-float"
        >
          {search.isError && (
            <li role="presentation" className="px-4 py-3 text-sm text-danger-text">
              {placeErrorMessage(search.error)}
            </li>
          )}
          {search.isPending && !search.isError && (
            <li role="presentation" className="px-4 py-3 text-sm text-muted">
              Looking…
            </li>
          )}
          {search.isSuccess && results.length === 0 && (
            <li role="presentation" className="px-4 py-3 text-sm text-muted">
              Nothing found. Try another name or street.
            </li>
          )}
          {results.map((place, i) => (
            <li
              key={providerKey(place)}
              id={`${listId}-${i}`}
              role="option"
              aria-selected={i === active}
              // Keep focus in the input so the click lands before blur closes the list.
              onMouseDown={(e) => e.preventDefault()}
              onClick={() => pick(place)}
              className={`flex cursor-pointer items-start gap-3 px-4 py-2.5 ${
                i === active ? "bg-raised" : "hover:bg-raised"
              }`}
            >
              <Icon name={categoryIcon(place.category)} size={18} className="mt-0.5 shrink-0 text-muted" />
              <span className="min-w-0">
                <span className="block truncate font-bold">{place.name}</span>
                <span className="block truncate text-sm text-muted">
                  {[place.category !== "OTHER" ? categoryName(place.category) : null, place.address]
                    .filter(Boolean)
                    .join(" · ")}
                </span>
              </span>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
