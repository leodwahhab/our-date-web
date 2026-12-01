package com.ourdate.api.places;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.couple.PartnerLookup;
import com.ourdate.api.places.PlaceRepository.FlaggedPlace;
import com.ourdate.api.places.PlaceRepository.Flags;
import com.ourdate.api.places.PlaceRepository.Place;
import com.ourdate.api.places.provider.PlaceDetails;
import com.ourdate.api.places.provider.ProviderException;
import com.ourdate.api.places.provider.ProviderPlace;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Our places and the per-user favorite / want-to-go flags. A user sees their own flags and their
 * current partner's (resolved at read time, so flags set before the couple formed are included and
 * leaving hides them again); nobody else's.
 */
@Service
public class PlaceService {

	private static final Logger log = LoggerFactory.getLogger(PlaceService.class);

	/** The partner's public profile, as the app already shows it. */
	public record Partner(UUID id, String displayName, String avatarUrl) {
	}

	/** A place with the caller's flags and, when in a couple, the partner's. */
	public record PlaceView(Place place, Flags mine, Partner partner, Flags partnerFlags) {
	}

	/** One map marker: a place flagged by the caller and/or the partner. */
	public record MarkerView(Place place, Flags mine, Flags partner) {
	}

	public record MarkersView(List<MarkerView> places, Partner partner) {
	}

	private final PlaceRepository places;

	private final PlaceDetailsLookup details;

	private final PartnerLookup partners;

	private final Clock clock;

	PlaceService(PlaceRepository places, PlaceDetailsLookup details, PartnerLookup partners,
			Clock clock) {
		this.places = places;
		this.details = details;
		this.partners = partners;
		this.clock = clock;
	}

	/**
	 * Our place for a provider place, created on first use. The snapshot comes from the provider's
	 * details lookup when it answers (so a client can't rename a shared place); otherwise from the
	 * client's copy, marked unverified and re-checked on the next upsert.
	 */
	public Place upsert(ProviderPlace clientSnapshot) {
		Optional<Place> existing = this.places.findByRef(clientSnapshot.ref());
		if (existing.isPresent() && existing.get().verified()) {
			return existing.get();
		}
		Optional<ProviderPlace> confirmed = confirm(clientSnapshot);
		if (existing.isPresent()) {
			if (confirmed.isEmpty()) {
				return existing.get();
			}
			this.places.updateVerifiedSnapshot(existing.get().id(), confirmed.get());
			return this.places.findById(existing.get().id()).orElseThrow();
		}
		this.places.insertIfAbsent(UUID.randomUUID(), confirmed.orElse(clientSnapshot), confirmed.isPresent());
		return this.places.findByRef(clientSnapshot.ref()).orElseThrow();
	}

	private Optional<ProviderPlace> confirm(ProviderPlace clientSnapshot) {
		try {
			return this.details.find(clientSnapshot.ref())
				.map(PlaceDetails::place)
				// Keep the ref exactly as the client sent it (it is the key).
				.map(p -> new ProviderPlace(clientSnapshot.ref(), p.name(), p.location(), p.category(), p.address()));
		}
		catch (ProviderException ex) {
			log.info("Details lookup failed for {}, keeping the client snapshot: {}", clientSnapshot.ref(),
					ex.getMessage());
			return Optional.empty();
		}
	}

	/** @throws com.ourdate.api.error.ApiException {@code place_not_found} */
	@Transactional(readOnly = true)
	public PlaceView get(UUID userId, UUID placeId) {
		Place place = this.places.findById(placeId).orElseThrow(PlaceErrors::placeNotFound);
		return view(userId, place);
	}

	/**
	 * Sets the caller's flags; {@code null} leaves a flag unchanged.
	 * @throws com.ourdate.api.error.ApiException {@code place_not_found}
	 */
	@Transactional
	public PlaceView setFlags(UUID userId, UUID placeId, Boolean favorite, Boolean wantToGo) {
		Place place = this.places.findById(placeId).orElseThrow(PlaceErrors::placeNotFound);
		Flags current = this.places.lockFlags(userId, placeId);
		Instant now = this.clock.instant();
		boolean fav = favorite != null ? favorite : current.favorite();
		boolean wtg = wantToGo != null ? wantToGo : current.wantToGo();
		Flags updated = new Flags(fav, wtg, fav ? (current.favorite() ? current.favoritedAt() : now) : null,
				wtg ? (current.wantToGo() ? current.wantToGoAt() : now) : null);
		this.places.saveFlags(userId, placeId, updated);
		return view(userId, place);
	}

	/** Places the caller or their partner marked, for the map. */
	@Transactional(readOnly = true)
	public MarkersView markers(UUID userId) {
		Map<UUID, Place> placeById = new LinkedHashMap<>();
		Map<UUID, Flags> mine = new LinkedHashMap<>();
		Map<UUID, Flags> theirs = new LinkedHashMap<>();
		for (FlaggedPlace row : this.places.findFlagsOfUserAndPartner(userId)) {
			placeById.putIfAbsent(row.place().id(), row.place());
			(row.userId().equals(userId) ? mine : theirs).put(row.place().id(), row.flags());
		}
		List<MarkerView> markers = new ArrayList<>();
		placeById.forEach((id, place) -> markers.add(
				new MarkerView(place, mine.getOrDefault(id, Flags.NONE), theirs.getOrDefault(id, Flags.NONE))));
		return new MarkersView(markers, this.partners.partnerOf(userId).map(this::partner).orElse(null));
	}

	private PlaceView view(UUID userId, Place place) {
		Optional<UUID> partnerId = this.partners.partnerOf(userId);
		List<UUID> users = partnerId.map(p -> List.of(userId, p)).orElse(List.of(userId));
		Map<UUID, Flags> flags = new LinkedHashMap<>();
		this.places.findFlags(place.id(), users).forEach(row -> flags.put(row.userId(), row.flags()));
		Flags mine = flags.getOrDefault(userId, Flags.NONE);
		if (partnerId.isEmpty()) {
			return new PlaceView(place, mine, null, null);
		}
		return new PlaceView(place, mine, partner(partnerId.get()), flags.getOrDefault(partnerId.get(), Flags.NONE));
	}

	private Partner partner(UUID partnerId) {
		return this.places.findProfile(partnerId)
			.map(p -> new Partner(partnerId, p.displayName(), p.avatarUrl()))
			.orElseThrow();
	}

}
