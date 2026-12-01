"use client";

import { useState } from "react";

/** Up to two initials: first letters of the first and last words. */
export function initials(name: string): string {
  const words = name.trim().split(/\s+/).filter(Boolean);
  if (words.length === 0) return "?";
  const first = Array.from(words[0])[0] ?? "";
  const last = words.length > 1 ? (Array.from(words[words.length - 1])[0] ?? "") : "";
  return (first + last).toLocaleUpperCase();
}

type AvatarProps = {
  name: string;
  avatarUrl?: string | null;
  size?: number;
};

/** Profile photo (from Google), or the user's initials when there is none or it fails to load. */
export function Avatar({ name, avatarUrl, size = 40 }: AvatarProps) {
  const [failedUrl, setFailedUrl] = useState<string | null>(null);
  const style = { width: size, height: size };

  if (avatarUrl && failedUrl !== avatarUrl) {
    return (
      // A remote profile photo of unknown host and size: next/image would need every host allow-listed.
      // eslint-disable-next-line @next/next/no-img-element
      <img
        src={avatarUrl}
        alt={name}
        width={size}
        height={size}
        style={style}
        referrerPolicy="no-referrer"
        className="shrink-0 rounded-full object-cover"
        onError={() => setFailedUrl(avatarUrl)}
      />
    );
  }

  return (
    <span
      role="img"
      aria-label={name}
      style={{ ...style, fontSize: size * 0.4 }}
      className="inline-flex shrink-0 items-center justify-center rounded-full bg-raised font-bold text-foreground"
    >
      {initials(name)}
    </span>
  );
}
