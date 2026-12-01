"use client";

import { useSyncExternalStore } from "react";

const noSubscription = () => () => {};

/** `window.location.origin` in the browser, "" during server rendering (no hydration mismatch). */
export function useOrigin(): string {
  return useSyncExternalStore(
    noSubscription,
    () => window.location.origin,
    () => "",
  );
}

/** True when the Web Share API is available (most phones), false on the server. */
export function useCanShare(): boolean {
  return useSyncExternalStore(
    noSubscription,
    () => typeof navigator !== "undefined" && typeof navigator.share === "function",
    () => false,
  );
}

const storageListeners = new Set<() => void>();

function subscribeToStorage(listener: () => void) {
  storageListeners.add(listener);
  window.addEventListener("storage", listener);
  return () => {
    storageListeners.delete(listener);
    window.removeEventListener("storage", listener);
  };
}

const memoryFlags = new Map<string, boolean>();

function readFlag(key: string): boolean {
  const remembered = memoryFlags.get(key);
  if (remembered !== undefined) return remembered;
  try {
    return window.localStorage.getItem(key) === "1";
  } catch {
    return false;
  }
}

/**
 * A per-browser yes/no remembered in localStorage (e.g. "dismissed the welcome card").
 * Reads false on the server and when storage is unavailable.
 */
export function useLocalFlag(key: string): [boolean, (value: boolean) => void] {
  const value = useSyncExternalStore(
    subscribeToStorage,
    () => readFlag(key),
    () => false,
  );
  function set(next: boolean) {
    memoryFlags.set(key, next);
    try {
      if (next) window.localStorage.setItem(key, "1");
      else window.localStorage.removeItem(key);
    } catch {
      // Storage blocked: the in-memory value lasts until the page reloads.
    }
    storageListeners.forEach((listener) => listener());
  }
  return [value, set];
}
