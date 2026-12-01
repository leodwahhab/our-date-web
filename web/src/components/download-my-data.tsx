"use client";

import { Button } from "@/components/ui/button";
import { useDownloadMyData } from "@/lib/export";

type DownloadMyDataProps = {
  className?: string;
  /** Sitting on a raised surface: use a lighter button so it still stands out. */
  onRaised?: boolean;
};

/** "Download my data (JSON)" with its own pending and error states. */
export function DownloadMyData({ className = "", onRaised = false }: DownloadMyDataProps) {
  const download = useDownloadMyData();

  return (
    <div className={className}>
      <Button
        variant="secondary"
        onClick={() => download.mutate()}
        disabled={download.isPending}
        className={onRaised ? "bg-raised-hover hover:bg-[#41454d]" : undefined}
      >
        {download.isPending ? "Preparing…" : "Download my data (JSON)"}
      </Button>
      {download.isError && (
        <p role="alert" className="mt-2 text-sm text-danger-text">
          We couldn&apos;t prepare your data. Please try again.
        </p>
      )}
    </div>
  );
}
