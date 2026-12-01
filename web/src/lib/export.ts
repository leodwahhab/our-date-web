"use client";

import { useMutation } from "@tanstack/react-query";
import { api } from "@/lib/api/client";
import { unwrap } from "@/lib/api/errors";

/** Saves the user's own data (GET /api/me/export) as a JSON file. */
export async function downloadMyData(): Promise<void> {
  const data = await unwrap(api.GET("/api/me/export"));
  const blob = new Blob([JSON.stringify(data, null, 2)], { type: "application/json" });
  const url = URL.createObjectURL(blob);
  try {
    const link = document.createElement("a");
    link.href = url;
    link.download = `ourdate-export-${data.exportedAt.slice(0, 10)}.json`;
    document.body.append(link);
    link.click();
    link.remove();
  } finally {
    // Let the browser start the download before freeing the blob.
    setTimeout(() => URL.revokeObjectURL(url), 0);
  }
}

export function useDownloadMyData() {
  return useMutation({ mutationFn: downloadMyData });
}
