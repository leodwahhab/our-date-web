"use client";

import { useId, useState } from "react";
import { Avatar } from "@/components/avatar";
import {
  categoryName,
  placeErrorMessage,
  usePlace,
  useSetPlaceFlags,
  useUpsertPlace,
  type FlagChange,
  type ProviderPlace,
} from "@/lib/places";
import { PlaceVisits } from "@/components/visits/place-visits";
import { Icon, categoryIcon } from "./icons";
import { PlaceInfoSection } from "./place-info";
import { ActionButton, AddToDateAction, BeenHereAction, type PlaceActionContext } from "./place-actions";

/** What the sheet shows: a provider place, plus our id once it exists. */
export type PlaceSelection = { place: ProviderPlace; placeId: string | null };

type PlaceSheetContentProps = {
  selection: PlaceSelection;
  /** Called once the place exists in our database (after the first interaction). */
  onPlaceId: (placeId: string) => void;
};

/** Place details and actions (plan-ux screen 3). */
export function PlaceSheetContent({ selection, onPlaceId }: PlaceSheetContentProps) {
  const { place, placeId } = selection;
  const detail = usePlace(placeId);
  const upsert = useUpsertPlace();
  const setFlags = useSetPlaceFlags();
  const [error, setError] = useState<unknown>(null);
  const [logging, setLogging] = useState(false);
  const visitFormId = useId();

  async function ensurePlaceId(): Promise<string> {
    if (placeId) return placeId;
    const created = await upsert.mutateAsync(place);
    onPlaceId(created.id);
    return created.id;
  }

  const context: PlaceActionContext = { place, placeId, ensurePlaceId };

  const mine = detail.data?.mine ?? { favorite: false, wantToGo: false };
  const pending = setFlags.isPending ? setFlags.variables?.change : undefined;
  const favorite = pending?.favorite ?? mine.favorite;
  const wantToGo = pending?.wantToGo ?? mine.wantToGo;
  const busy = upsert.isPending || setFlags.isPending || (placeId !== null && detail.isPending);

  async function toggle(change: FlagChange) {
    setError(null);
    try {
      const id = await ensurePlaceId();
      await setFlags.mutateAsync({ id, change });
    } catch (e) {
      setError(e);
    }
  }

  const shown = detail.data?.place ?? place;
  const partner = detail.data?.partner;

  return (
    <div className="flex flex-col gap-4">
      <div className="flex items-start gap-3">
        <span className="mt-1 flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-raised text-muted">
          <Icon name={categoryIcon(shown.category)} size={20} />
        </span>
        <div className="min-w-0">
          <h2 className="text-xl leading-tight font-extrabold">{shown.name}</h2>
          <p className="text-sm text-muted">
            {[categoryName(shown.category), shown.address].filter(Boolean).join(" · ")}
          </p>
        </div>
      </div>

      <PlaceInfoSection place={place} />

      {partner && (partner.favorite || partner.wantToGo) && (
        <p className="flex items-center gap-2 rounded-card bg-raised px-3 py-2 text-sm font-semibold">
          <Avatar name={partner.partner.displayName} avatarUrl={partner.partner.avatarUrl} size={24} />
          <span>
            {partner.partner.displayName}{" "}
            {partner.favorite && partner.wantToGo
              ? "loves this and wants to go"
              : partner.favorite
                ? "loves this"
                : "wants to go here"}
          </span>
          <Icon
            name={partner.favorite ? "heart" : "bookmark"}
            size={16}
            filled
            className="ml-auto text-highlight"
          />
        </p>
      )}

      <div className="grid grid-cols-4 gap-2" aria-busy={busy}>
        <ActionButton
          icon="heart"
          label="Favorite"
          pressed={favorite}
          disabled={busy}
          onClick={() => toggle({ favorite: !favorite })}
        />
        <ActionButton
          icon="bookmark"
          label="Want to go"
          pressed={wantToGo}
          disabled={busy}
          onClick={() => toggle({ wantToGo: !wantToGo })}
        />
        <BeenHereAction
          {...context}
          open={logging}
          formId={visitFormId}
          onToggle={() => setLogging((l) => !l)}
        />
        <AddToDateAction {...context} />
      </div>

      {(error || detail.isError) && (
        <p role="alert" className="text-sm text-danger-text">
          {placeErrorMessage(error ?? detail.error)}
        </p>
      )}

      <PlaceVisits
        context={context}
        formId={visitFormId}
        logging={logging}
        onLoggingChange={setLogging}
      />

      {!partner && !favorite && !wantToGo && (
        <p className="text-sm text-muted">
          Save it as a favorite or a place we want to go, and it stays on our map.
        </p>
      )}
    </div>
  );
}
