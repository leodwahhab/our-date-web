"use client";

import { useRouter } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { Button } from "@/components/ui/button";
import { Input, Label } from "@/components/ui/input";
import { normalizeInviteCode } from "@/lib/couple";
import { joinPath } from "@/lib/routes";

/** "I have an invite code": type the code, then continue on the join landing. */
export function EnterCode() {
  const router = useRouter();
  const inputId = useId();
  const [code, setCode] = useState("");
  const normalized = normalizeInviteCode(code);

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (normalized) router.push(joinPath(normalized));
  }

  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-3 rounded-card bg-surface p-6 shadow-soft">
      <Label htmlFor={inputId} className="text-base">
        Invite code
      </Label>
      <Input
        id={inputId}
        value={code}
        onChange={(event) => setCode(event.target.value)}
        placeholder="K7M2-QX9P"
        autoComplete="off"
        autoCapitalize="characters"
        spellCheck={false}
        maxLength={32}
        aria-describedby={`${inputId}-hint`}
        className="h-12 font-mono text-xl tracking-widest uppercase"
      />
      <p id={`${inputId}-hint`} className="text-sm text-muted">
        8 letters and numbers. Dashes and spaces are fine.
      </p>
      <Button type="submit" disabled={!normalized}>
        Continue
      </Button>
    </form>
  );
}
