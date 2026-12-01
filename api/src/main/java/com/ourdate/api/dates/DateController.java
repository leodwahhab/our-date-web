package com.ourdate.api.dates;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.dates.DateRepository.Note;
import com.ourdate.api.dates.DateRepository.Person;
import com.ourdate.api.dates.DateRepository.Status;
import com.ourdate.api.dates.DateRepository.StopPlace;
import com.ourdate.api.dates.DateService.DateInput;
import com.ourdate.api.dates.DateService.DateView;
import com.ourdate.api.dates.DateService.When;
import com.ourdate.api.places.PlaceController.PlaceResponse;
import com.ourdate.api.places.provider.TravelMode;
import com.ourdate.api.user.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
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
 * Dates: plan (with ordered stops), edit (either partner, last write wins), list, delete, and the
 * "Did this happen?" confirm / cancel. See {@link DateService}.
 */
@RestController
public class DateController {

	public enum DateStatus {

		PLANNED, DONE, CANCELLED

	}

	public record DatePersonResponse(@NotNull UUID id, @NotNull String displayName,
			@Schema(description = "Profile photo. Absent: show initials.") String avatarUrl) {

		static DatePersonResponse of(Person p) {
			return p == null ? null : new DatePersonResponse(p.id(), p.displayName(), p.avatarUrl());
		}

	}

	@Schema(description = "One person's note on a date. Both partners read each other's notes on a shared date.")
	public record DateNoteResponse(@NotNull DatePersonResponse author,
			@NotNull @Schema(description = "The caller wrote it (and edits it through the date's note field)") boolean mine,
			@NotNull String body, @NotNull Instant updatedAt) {
	}

	public record DateStopResponse(@NotNull @Schema(description = "0-based order in the route") int position,
			@NotNull PlaceResponse place) {
	}

	@Schema(description = "A date the caller may see")
	public record DateResponse(@NotNull UUID id, @NotNull String title, @NotNull Instant startsAt,
			@NotNull DateStatus status, @NotNull TravelMode travelMode,
			@NotNull @Schema(description = "Belongs to the caller's couple (both partners see and edit it). "
					+ "False: a personal date only the caller sees.") boolean shared,
			@NotNull @Schema(description = "Planned and its time has passed: ask \"Did this happen?\"") boolean awaitingConfirmation,
			@NotNull List<DateStopResponse> stops, @NotNull List<DateNoteResponse> notes,
			@Schema(description = "Absent if they deleted their account") DatePersonResponse createdBy,
			@Schema(description = "Who changed it last. Absent if they deleted their account.") DatePersonResponse updatedBy,
			@NotNull Instant createdAt, @NotNull Instant updatedAt) {

		static DateResponse of(DateView v, UUID viewer) {
			var d = v.date();
			List<DateStopResponse> stops = new ArrayList<>();
			for (int i = 0; i < v.stops().size(); i++) {
				stops.add(new DateStopResponse(i, place(v.stops().get(i))));
			}
			return new DateResponse(d.id(), d.title(), d.startsAt(), status(d.status()), d.travelMode(), d.shared(),
					v.awaitingConfirmation(), List.copyOf(stops),
					v.notes().stream().map(n -> note(n, viewer)).toList(), DatePersonResponse.of(v.createdBy()),
					DatePersonResponse.of(v.updatedBy()), d.createdAt(), d.updatedAt());
		}

		private static PlaceResponse place(StopPlace p) {
			return new PlaceResponse(p.id(), p.provider(), p.providerId(), p.name(), p.lat(), p.lon(), p.category(),
					p.address());
		}

		private static DateNoteResponse note(Note n, UUID viewer) {
			return new DateNoteResponse(DatePersonResponse.of(n.author()), n.author().id().equals(viewer), n.body(),
					n.updatedAt());
		}

		private static DateStatus status(Status s) {
			return DateStatus.valueOf(s.name());
		}

	}

	public record DateListResponse(@NotNull List<DateResponse> dates) {
	}

	@Schema(description = "A date's plan. Saving replaces all of it (last write wins).")
	public record DateFields(@NotBlank @Size(max = 120) String title, @NotNull Instant startsAt,
			@NotNull TravelMode travelMode,
			@NotNull @Size(min = 1, max = DateService.MAX_STOPS) @Schema(description = "Our place ids, in route order. "
					+ "A place may appear more than once.") List<@NotNull UUID> stopPlaceIds,
			@Size(max = 2000) @Schema(description = "The caller's own note. Omitted or blank: removed. "
					+ "The partner's note is never changed.") String note) {

		DateInput toInput() {
			return new DateInput(this.title, this.startsAt, this.travelMode, this.stopPlaceIds, this.note);
		}

	}

	public record DateStopsRequest(@NotNull @Size(min = 1, max = DateService.MAX_STOPS) @Schema(
			description = "Our place ids, in route order") List<@NotNull UUID> placeIds) {
	}

	public record AddDateStopRequest(@NotNull UUID placeId) {
	}

	public record ConfirmDateRequest(@Schema(description = "The date's day in the person's time zone (yyyy-MM-dd), "
			+ "used for the visits. Absent: the start time's UTC day.") LocalDate visitedOn) {
	}

	private final DateService dates;

	public DateController(DateService dates) {
		this.dates = dates;
	}

	@PostMapping("/api/dates")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "createDate",
			summary = "Plan a date: shared with my couple if I'm in one, personal while solo")
	@ApiResponse(responseCode = "201", description = "The date")
	@ApiResponse(responseCode = "400", description = "A bad field (blank title, no stops, more than 25 stops)")
	@ApiResponse(responseCode = "404", description = "place_not_found (a stop)")
	public DateResponse createDate(CurrentUser user, @Valid @RequestBody DateFields request) {
		return DateResponse.of(this.dates.create(user.id(), request.toInput()), user.id());
	}

	@GetMapping("/api/dates")
	@Operation(operationId = "listDates", summary = "My dates and my couple's dates")
	@ApiResponse(responseCode = "200", description = "UPCOMING: soonest first. PAST: most recent first. "
			+ "Absent: all, soonest first.")
	public DateListResponse listDates(CurrentUser user,
			@Parameter(description = "Only dates starting from now (UPCOMING) or before now (PAST)") @RequestParam(
					required = false) When when) {
		return new DateListResponse(
				this.dates.list(user.id(), when).stream().map(v -> DateResponse.of(v, user.id())).toList());
	}

	@GetMapping("/api/dates/{id}")
	@Operation(operationId = "getDate", summary = "One date")
	@ApiResponse(responseCode = "200", description = "The date")
	@ApiResponse(responseCode = "404", description = "date_not_found")
	public DateResponse getDate(CurrentUser user, @PathVariable UUID id) {
		return DateResponse.of(this.dates.get(user.id(), id), user.id());
	}

	@PutMapping("/api/dates/{id}")
	@Operation(operationId = "updateDate", summary = "Edit a planned date (last write wins) and my note on it")
	@ApiResponse(responseCode = "200", description = "The updated date")
	@ApiResponse(responseCode = "400", description = "A bad field")
	@ApiResponse(responseCode = "404", description = "date_not_found, place_not_found")
	@ApiResponse(responseCode = "409", description = "date_closed (done or cancelled)")
	public DateResponse updateDate(CurrentUser user, @PathVariable UUID id, @Valid @RequestBody DateFields request) {
		return DateResponse.of(this.dates.update(user.id(), id, request.toInput()), user.id());
	}

	@DeleteMapping("/api/dates/{id}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteDate", summary = "Delete a date for both of us (visits it created stay)")
	@ApiResponse(responseCode = "204", description = "Deleted")
	@ApiResponse(responseCode = "404", description = "date_not_found")
	public void deleteDate(CurrentUser user, @PathVariable UUID id) {
		this.dates.delete(user.id(), id);
	}

	@PutMapping("/api/dates/{id}/stops")
	@Operation(operationId = "setDateStops", summary = "Replace a planned date's ordered stops")
	@ApiResponse(responseCode = "200", description = "The updated date")
	@ApiResponse(responseCode = "400", description = "No stops, or more than 25")
	@ApiResponse(responseCode = "404", description = "date_not_found, place_not_found")
	@ApiResponse(responseCode = "409", description = "date_closed")
	public DateResponse setDateStops(CurrentUser user, @PathVariable UUID id,
			@Valid @RequestBody DateStopsRequest request) {
		return DateResponse.of(this.dates.setStops(user.id(), id, request.placeIds()), user.id());
	}

	@PostMapping("/api/dates/{id}/stops")
	@Operation(operationId = "addDateStop", summary = "Add a stop at the end of a planned date")
	@ApiResponse(responseCode = "200", description = "The updated date")
	@ApiResponse(responseCode = "404", description = "date_not_found, place_not_found")
	@ApiResponse(responseCode = "409", description = "date_closed, too_many_stops")
	public DateResponse addDateStop(CurrentUser user, @PathVariable UUID id,
			@Valid @RequestBody AddDateStopRequest request) {
		return DateResponse.of(this.dates.addStop(user.id(), id, request.placeId()), user.id());
	}

	@PostMapping("/api/dates/{id}/confirm")
	@Operation(operationId = "confirmDate",
			summary = "\"It happened\": mark the date done and log a visit at each stop for both of us")
	@ApiResponse(responseCode = "200", description = "The done date. Confirming again changes nothing.")
	@ApiResponse(responseCode = "400", description = "invalid_visit_date (not the date's day)")
	@ApiResponse(responseCode = "404", description = "date_not_found")
	@ApiResponse(responseCode = "409", description = "date_not_started, date_cancelled")
	public DateResponse confirmDate(CurrentUser user, @PathVariable UUID id,
			@RequestBody(required = false) ConfirmDateRequest request) {
		return DateResponse.of(this.dates.confirm(user.id(), id, request == null ? null : request.visitedOn()),
				user.id());
	}

	@PostMapping("/api/dates/{id}/cancel")
	@Operation(operationId = "cancelDate", summary = "\"It didn't happen\": cancel the date (no visits)")
	@ApiResponse(responseCode = "200", description = "The cancelled date. Cancelling again changes nothing.")
	@ApiResponse(responseCode = "404", description = "date_not_found")
	@ApiResponse(responseCode = "409", description = "date_already_done")
	public DateResponse cancelDate(CurrentUser user, @PathVariable UUID id) {
		return DateResponse.of(this.dates.cancel(user.id(), id), user.id());
	}

}
