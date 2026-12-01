"use client";

import { useRouter } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { normalizeInviteCode } from "@/lib/couple";

/** "I have an invite code": type the code, then continue on the join landing. */
export function EnterCode() {
  const router = useRouter();
  const inputId = useId();
  const [code, setCode] = useState("");
  const normalized = normalizeInviteCode(code);

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (normalized) router.push(`/join/${encodeURIComponent(normalized)}`);
  }

  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-3 rounded-2xl bg-surface p-6">
      <label htmlFor={inputId} className="font-semibold">
        Invite code
      </label>
      <input
        id={inputId}
        value={code}
        onChange={(event) => setCode(event.target.value)}
        placeholder="K7M2-QX9P"
        autoComplete="off"
        autoCapitalize="characters"
        spellCheck={false}
        maxLength={32}
        className="h-12 rounded-2xl bg-raised px-4 font-mono text-xl tracking-widest uppercase"
      />
      <button
        type="submit"
        disabled={!normalized}
        className="h-11 rounded-full bg-brand px-5 font-extrabold text-brand-foreground disabled:opacity-50"
      >
        Continue
      </button>
    </form>
  );
}
