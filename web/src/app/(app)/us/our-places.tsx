"use client";

import Link from "next/link";
import { Icon, categoryIcon } from "@/components/map/icons";
import { buttonVariants } from "@/components/ui/button";
import { Card, CardTitle } from "@/components/ui/card";
import { EmptyState, ErrorState, LoadingState } from "@/components/ui/states";
import { categoryName, useMarkers, type MapMarker, type PlacePartner } from "@/lib/places";

type Group = { key: "favorite" | "wantToGo"; title: string; icon: "heart" | "bookmark" };

const GROUPS: Group[] = [
  { key: "favorite", title: "Favorites", icon: "heart" },
  { key: "wantToGo", title: "Want to go", icon: "bookmark" },
];

/** Who set this flag, in words (never color alone). */
function whoSet(marker: MapMarker, key: Group["key"], partner?: PlacePartner): string {
  const mine = marker.mine[key];
  const theirs = partner !== undefined && marker.partner[key];
  if (mine && theirs) return "Both of us";
  if (theirs) return partner.displayName;
  return "You";
}

/**
 * The Us tab's shared list (plan-ux screen 7): our favorites and want-to-go places, each with who
 * saved it. The partner's appear only while we're a couple (the API decides).
 */
export function OurPlaces() {
  const markers = useMarkers();

  if (markers.isPending) return <LoadingState label="Loading our places" height="h-32" />;
  if (markers.isError) {
    return (
      <ErrorState
        title="We couldn't load our places."
        description="Check your connection, then try again."
        onRetry={() => markers.refetch()}
      />
    );
  }

  const { places, partner } = markers.data;
  if (places.length === 0) {
    return (
      <EmptyState
        icon={<Icon name="heart" size={22} />}
        title="No places yet"
        description="Search a place you love and add it to your favorites. It shows up here for both of us."
        action={
          <Link href="/" className={buttonVariants({ variant: "secondary" })}>
            Open our map
          </Link>
        }
      />
    );
  }

  return (
    <Card aria-labelledby="our-places-heading">
      <CardTitle id="our-places-heading">Our places</CardTitle>
      {GROUPS.map((group) => {
        const list = places.filter((m) => m.mine[group.key] || (partner !== undefined && m.partner[group.key]));
        if (list.length === 0) return null;
        const headingId = `our-places-${group.key}`;
        return (
          <div key={group.key} className="mt-4">
            <h3 id={headingId} className="flex items-center gap-2 text-sm font-extrabold text-muted">
              <Icon name={group.icon} size={16} filled className="text-highlight" />
              {group.title}
              <span className="font-semibold">({list.length})</span>
            </h3>
            <ul aria-labelledby={headingId} className="mt-2 flex flex-col gap-2">
              {list.map((m) => (
                <li key={m.place.id} className="flex items-center gap-3 rounded-card bg-raised px-3 py-2.5">
                  <span className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-surface text-muted">
                    <Icon name={categoryIcon(m.place.category)} size={18} />
                  </span>
                  <span className="min-w-0 flex-1">
                    <span className="block truncate font-bold">{m.place.name}</span>
                    <span className="block truncate text-sm text-muted">
                      {[categoryName(m.place.category), m.place.address].filter(Boolean).join(" · ")}
                    </span>
                  </span>
                  <span className="shrink-0 rounded-full bg-surface px-2.5 py-1 text-xs font-bold">
                    {whoSet(m, group.key, partner)}
                  </span>
                </li>
              ))}
            </ul>
          </div>
        );
      })}
    </Card>
  );
}
