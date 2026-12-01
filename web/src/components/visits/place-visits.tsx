"use client";

import { useState } from "react";
import type { PlaceActionContext } from "@/components/map/place-actions";
import { useMyCouple } from "@/lib/couple";
import {
  useCreateVisit,
  useDeleteVisit,
  usePlaceVisits,
  useUpdateVisit,
  visitErrorMessage,
  type Visit,
  type VisitFields,
} from "@/lib/visits";
import { VisitForm } from "./visit-form";
import { VisitHistory } from "./visit-history";

/** The form, with the "With <partner>" toggle once we know there is a partner. */
function CoupleAwareVisitForm(props: Omit<Parameters<typeof VisitForm>[0], "partnerName">) {
  const couple = useMyCouple();
  return <VisitForm {...props} partnerName={couple.data?.partner?.displayName} />;
}

type PlaceVisitsProps = {
  context: PlaceActionContext;
  /** Id for the "Log a visit" form (the "I've been here" button controls it). */
  formId?: string;
  /** The "Log a visit" form is open (toggled by `BeenHereAction`). */
  logging: boolean;
  onLoggingChange: (logging: boolean) => void;
};

/** The place sheet's visits: the "Log a visit" form and our visit history here. */
export function PlaceVisits({ context, formId, logging, onLoggingChange }: PlaceVisitsProps) {
  const visits = usePlaceVisits(context.placeId);
  const create = useCreateVisit();
  const update = useUpdateVisit();
  const remove = useDeleteVisit();
  const [editing, setEditing] = useState<Visit | null>(null);
  const [saveError, setSaveError] = useState<unknown>(null);
  const [status, setStatus] = useState<string | null>(null);
  const [loggingBusy, setLoggingBusy] = useState(false);

  const list = visits.data ?? [];
  const deleting = new Set(remove.isPending && remove.variables ? [remove.variables] : []);

  async function logVisit(fields: VisitFields) {
    setSaveError(null);
    setLoggingBusy(true);
    try {
      const placeId = await context.ensurePlaceId();
      await create.mutateAsync({ placeId, fields });
      onLoggingChange(false);
      setStatus("Saved! It's on our map now.");
    } catch (e) {
      setSaveError(e);
    } finally {
      setLoggingBusy(false);
    }
  }

  async function saveEdit(visit: Visit, fields: VisitFields) {
    setSaveError(null);
    try {
      await update.mutateAsync({ id: visit.id, fields });
      setEditing(null);
      setStatus("Visit updated.");
    } catch (e) {
      setSaveError(e);
    }
  }

  async function deleteVisit(visit: Visit) {
    setSaveError(null);
    try {
      await remove.mutateAsync(visit.id);
      setStatus("Visit deleted.");
    } catch (e) {
      setSaveError(e);
    }
  }

  return (
    <section aria-label="Our visits" className="flex flex-col gap-3">
      <p role="status" className="sr-only">
        {status}
      </p>
      {logging && (
        <CoupleAwareVisitForm
          id={formId}
          submitting={loggingBusy}
          error={saveError}
          onSubmit={logVisit}
          onCancel={() => {
            setSaveError(null);
            onLoggingChange(false);
          }}
        />
      )}
      {list.length > 0 && <h3 className="text-base font-extrabold">Our visits here</h3>}
      {editing && !logging ? (
        <CoupleAwareVisitForm
          key={editing.id}
          visit={editing}
          submitting={update.isPending}
          error={saveError}
          onSubmit={(fields) => saveEdit(editing, fields)}
          onCancel={() => {
            setSaveError(null);
            setEditing(null);
          }}
        />
      ) : null}
      <VisitHistory
        visits={editing && !logging ? list.filter((v) => v.id !== editing.id) : list}
        deleting={deleting}
        onEdit={(v) => {
          setSaveError(null);
          onLoggingChange(false);
          setEditing(v);
        }}
        onDelete={deleteVisit}
      />
      {!logging && !editing && saveError !== null && (
        <p role="alert" className="text-sm text-danger-text">
          {visitErrorMessage(saveError)}
        </p>
      )}
      {visits.isError && (
        <p role="alert" className="text-sm text-danger-text">
          We couldn&apos;t load our visits here. Let&apos;s try again in a moment.
        </p>
      )}
    </section>
  );
}
