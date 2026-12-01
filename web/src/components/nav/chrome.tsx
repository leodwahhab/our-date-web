"use client";

import { createContext, useContext, useEffect, useMemo, useState, type ReactNode } from "react";

type Chrome = {
  /** A sheet is open at its full snap point (the tab bar steps aside). */
  sheetFull: boolean;
  setSheetFull: (full: boolean) => void;
};

const ChromeContext = createContext<Chrome>({ sheetFull: false, setSheetFull: () => {} });

/** Shared state between the app's chrome (tab bar) and what opens over the map (the sheet). */
export function ChromeProvider({ children }: { children: ReactNode }) {
  const [sheetFull, setSheetFull] = useState(false);
  const value = useMemo(() => ({ sheetFull, setSheetFull }), [sheetFull]);
  return <ChromeContext.Provider value={value}>{children}</ChromeContext.Provider>;
}

export function useChrome(): Chrome {
  return useContext(ChromeContext);
}

/** Tells the chrome whether a sheet is full; resets when the sheet goes away. No-op without a provider. */
export function useReportSheetFull(full: boolean) {
  const { setSheetFull } = useChrome();
  useEffect(() => {
    setSheetFull(full);
    return () => setSheetFull(false);
  }, [full, setSheetFull]);
}
