package com.ourdate.api.visits;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.places.PlaceController.PlaceResponse;
import com.ourdate.api.user.CurrentUser;
import com.ourdate.api.visits.VisitRepository.VisibleVisit;
import com.ourdate.api.visits.VisitRepository.VisitPlace;
import com.ourdate.api.visits.VisitService.VisitInput;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Visits: log, edit, delete (owner only) and list (mine plus my partner's joint visits). See
 * {@link VisitService} for what "joint" means.
 */
@RestController
public class VisitController {

	static final String VISITED_ON_DESCRIPTION = "When it happened, as precisely as remembered: a year (2024), a month "
			+ "(2024-03) or a day (2024-03-15). Absent: we don't remember.";

	public record VisitOwnerResponse(@NotNull UUID id, @NotNull String displayName,
			@Schema(description = "Profile photo. Absent: show initials.") String avatarUrl) {
	}

	@Schema(description = "A visit the caller may see")
	public record VisitResponse(@NotNull UUID id, @NotNull PlaceResponse place,
			@Schema(description = VISITED_ON_DESCRIPTION, pattern = VisitedOn.PATTERN) String visitedOn,
			@NotNull @Schema(description = "The owner said they went with their partner") boolean withPartner,
			@NotNull @Schema(description = "Made together with the caller's current couple: visible to both partners. "
					+ "False for solo visits and for visits made with an ex-partner.") boolean joint,
			@NotNull @Schema(description = "The caller logged it (and can edit or delete it)") boolean mine,
			@NotNull VisitOwnerResponse owner, @Schema(minimum = "1", maximum = "5") Integer rating,
			@Schema(description = "Couple-private: the partner sees it on joint visits") String note,
			@NotNull Instant createdAt, @NotNull Instant updatedAt) {

		static VisitResponse of(VisibleVisit v, UUID viewer) {
			VisitPlace p = v.place();
			var visit = v.visit();
			return new VisitResponse(visit.id(),
					new PlaceResponse(p.id(), p.provider(), p.providerId(), p.name(), p.lat(), p.lon(), p.category(),
							p.address()),
					visit.visitedOn() == null ? null : visit.visitedOn().toString(), visit.withPartner(), v.joint(),
					visit.userId().equals(viewer),
					new VisitOwnerResponse(v.owner().id(), v.owner().displayName(), v.owner().avatarUrl()),
					visit.rating(), visit.note(), visit.createdAt(), visit.updatedAt());
		}

	}

	public record VisitListResponse(@NotNull List<VisitResponse> visits) {
	}

	@Schema(description = "A visit's editable fields. Omitted optional fields are cleared.")
	public record VisitFields(
			@Pattern(regexp = VisitedOn.PATTERN) @Schema(description = VISITED_ON_DESCRIPTION, example = "2024-03") String visitedOn,
			@NotNull @Schema(description = "We went together. Needs a partner in the couple.") Boolean withPartner,
			@Min(1) @Max(5) Integer rating, @Size(max = 2000) String note) {

		VisitInput toInput() {
			return new VisitInput(this.visitedOn == null || this.visitedOn.isBlank() ? null : VisitedOn.parse(this.visitedOn),
					this.withPartner, this.rating, this.note);
		}

	}

	public record CreateVisitRequest(@NotNull UUID placeId,
			@Pattern(regexp = VisitedOn.PATTERN) @Schema(description = VISITED_ON_DESCRIPTION, example = "2024-03") String visitedOn,
			@NotNull @Schema(description = "We went together. Needs a partner in the couple.") Boolean withPartner,
			@Min(1) @Max(5) Integer rating, @Size(max = 2000) String note) {

		VisitInput toInput() {
			return new VisitFields(this.visitedOn, this.withPartner, this.rating, this.note).toInput();
		}

	}

	private final VisitService visits;

	public VisitController(VisitService visits) {
		this.visits = visits;
	}

	@PostMapping("/api/visits")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "createVisit", summary = "Log a visit (\"I've been here\")")
	@ApiResponse(responseCode = "201", description = "The visit")
	@ApiResponse(responseCode = "400", description = "invalid_visit_date, visit_date_in_future, or a bad field "
			+ "(rating outside 1-5, note over 2000 characters)")
	@ApiResponse(responseCode = "404", description = "place_not_found")
	@ApiResponse(responseCode = "409", description = "partner_required (withPartner while solo)")
	public VisitResponse createVisit(CurrentUser user, @Valid @RequestBody CreateVisitRequest request) {
		return VisitResponse.of(this.visits.create(user.id(), request.placeId(), request.toInput()), user.id());
	}

	@GetMapping("/api/visits")
	@Operation(operationId = "listVisits", summary = "My visits and my partner's joint visits, newest first")
	@ApiResponse(responseCode = "200", description = "Visits the caller may see")
	public VisitListResponse listVisits(CurrentUser user,
			@Parameter(description = "Only visits at this place") @RequestParam(required = false) UUID placeId) {
		return new VisitListResponse(
				this.visits.list(user.id(), placeId).stream().map(v -> VisitResponse.of(v, user.id())).toList());
	}

	@PutMapping("/api/visits/{id}")
	@Operation(operationId = "updateVisit", summary = "Edit my visit (date, with partner, rating, note)")
	@ApiResponse(responseCode = "200", description = "The updated visit")
	@ApiResponse(responseCode = "400", description = "invalid_visit_date, visit_date_in_future, or a bad field")
	@ApiResponse(responseCode = "403", description = "not_visit_owner (my partner's joint visit)")
	@ApiResponse(responseCode = "404", description = "visit_not_found")
	@ApiResponse(responseCode = "409", description = "partner_required")
	public VisitResponse updateVisit(CurrentUser user, @PathVariable UUID id, @Valid @RequestBody VisitFields request) {
		return VisitResponse.of(this.visits.update(user.id(), id, request.toInput()), user.id());
	}

	@DeleteMapping("/api/visits/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteVisit", summary = "Delete my visit")
	@ApiResponse(responseCode = "204", description = "Deleted")
	@ApiResponse(responseCode = "403", description = "not_visit_owner (my partner's joint visit)")
	@ApiResponse(responseCode = "404", description = "visit_not_found")
	public void deleteVisit(CurrentUser user, @PathVariable UUID id) {
		this.visits.delete(user.id(), id);
	}

}
