"use client";

import { useDownloadMyData } from "@/lib/export";

/** "Download my data (JSON)" with its own pending and error states. */
export function DownloadMyData({ className = "" }: { className?: string }) {
  const download = useDownloadMyData();

  return (
    <div className={className}>
      <button
        type="button"
        onClick={() => download.mutate()}
        disabled={download.isPending}
        className="h-11 rounded-full bg-raised px-5 font-bold disabled:opacity-50"
      >
        {download.isPending ? "Preparing…" : "Download my data (JSON)"}
      </button>
      {download.isError && (
        <p role="alert" className="mt-2 text-sm text-danger-text">
          We couldn&apos;t prepare your data. Please try again.
        </p>
      )}
    </div>
  );
}
