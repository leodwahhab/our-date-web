package com.ourdate.api.couple;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

import com.ourdate.api.couple.CoupleRepository.Invite;
import com.ourdate.api.couple.CoupleRepository.Member;
import com.ourdate.api.couple.CoupleService.CoupleView;
import com.ourdate.api.couple.CoupleService.InvitePreview;
import com.ourdate.api.user.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The caller's couple: create, invite, join. Errors are problem details with a {@code code}
 * from {@link CoupleErrors}.
 */
@RestController
public class CoupleController {

	public record PartnerResponse(@NotNull UUID id, @NotNull String displayName,
			@Schema(description = "Profile photo. Absent: show initials.") String avatarUrl,
			@NotNull Instant joinedAt) {

		static PartnerResponse of(Member member) {
			return new PartnerResponse(member.userId(), member.displayName(), member.avatarUrl(), member.joinedAt());
		}

	}

	public record InviteResponse(
			@NotNull @Schema(description = "8 characters, e.g. K7M2QX9P. The web link is /join?code={code}.") String code,
			@NotNull Instant expiresAt, @NotNull boolean expired) {

		static InviteResponse of(Invite invite, Instant now) {
			return new InviteResponse(invite.code(), invite.expiresAt(), !invite.expiresAt().isAfter(now));
		}

	}

	public record CoupleResponse(@NotNull UUID id, @NotNull Instant createdAt,
			@Schema(description = "The other member. Absent until someone joins.") PartnerResponse partner,
			@Schema(description = "The current invite, possibly expired. Absent once the couple has two people.") InviteResponse invite) {

		static CoupleResponse of(CoupleView view, Instant now) {
			return new CoupleResponse(view.id(), view.createdAt(),
					view.partner() == null ? null : PartnerResponse.of(view.partner()),
					view.invite() == null ? null : InviteResponse.of(view.invite(), now));
		}

	}

	public record InviterResponse(@NotNull String displayName, String avatarUrl) {
	}

	public record InvitePreviewResponse(@NotNull String code, @NotNull InviterResponse inviter,
			@NotNull Instant expiresAt) {

		static InvitePreviewResponse of(InvitePreview preview) {
			return new InvitePreviewResponse(preview.code(),
					new InviterResponse(preview.inviter().displayName(), preview.inviter().avatarUrl()),
					preview.expiresAt());
		}

	}

	public record JoinCoupleRequest(@NotNull @NotBlank @Size(max = 32) String code) {
	}

	private final CoupleService couples;

	private final Clock clock;

	public CoupleController(CoupleService couples, Clock clock) {
		this.couples = couples;
		this.clock = clock;
	}

	@GetMapping("/api/couple")
	@Operation(operationId = "getMyCouple", summary = "Get my couple, partner and invite")
	@ApiResponse(responseCode = "200", description = "The caller's couple")
	@ApiResponse(responseCode = "404", description = "not_in_couple: the caller is solo")
	public CoupleResponse get(CurrentUser user) {
		return this.couples.findMyCouple(user.id())
			.map(view -> CoupleResponse.of(view, this.clock.instant()))
			.orElseThrow(CoupleErrors::notInCouple);
	}

	@PostMapping("/api/couple")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "createCouple", summary = "Create our couple, with a first 7-day invite")
	@ApiResponse(responseCode = "201", description = "Created")
	@ApiResponse(responseCode = "409", description = "already_in_couple")
	public CoupleResponse create(CurrentUser user) {
		return CoupleResponse.of(this.couples.create(user.id()), this.clock.instant());
	}

	@PostMapping("/api/couple/invite")
	@Operation(operationId = "regenerateInvite",
			summary = "Replace the invite with a new 7-day code (the old code stops working)")
	@ApiResponse(responseCode = "200", description = "The couple with its new invite")
	@ApiResponse(responseCode = "404", description = "not_in_couple")
	@ApiResponse(responseCode = "409", description = "couple_full")
	public CoupleResponse regenerateInvite(CurrentUser user) {
		return CoupleResponse.of(this.couples.regenerateInvite(user.id()), this.clock.instant());
	}

	@GetMapping("/api/invites/{code}")
	@Operation(operationId = "previewInvite", summary = "Who sent this invite, if the caller can accept it")
	@ApiResponse(responseCode = "200", description = "The caller can join")
	@ApiResponse(responseCode = "404", description = "invite_not_found")
	@ApiResponse(responseCode = "409", description = "already_in_couple, already_in_this_couple or couple_full")
	@ApiResponse(responseCode = "410", description = "invite_expired")
	public InvitePreviewResponse previewInvite(CurrentUser user, @PathVariable String code) {
		return InvitePreviewResponse.of(this.couples.previewInvite(user.id(), code));
	}

	@PostMapping("/api/couple/join")
	@Operation(operationId = "joinCouple", summary = "Join a couple with an invite code (no approval step)")
	@ApiResponse(responseCode = "200", description = "Joined")
	@ApiResponse(responseCode = "404", description = "invite_not_found")
	@ApiResponse(responseCode = "409", description = "already_in_couple, already_in_this_couple or couple_full")
	@ApiResponse(responseCode = "410", description = "invite_expired")
	public CoupleResponse join(CurrentUser user, @Valid @RequestBody JoinCoupleRequest request) {
		return CoupleResponse.of(this.couples.join(user.id(), request.code()), this.clock.instant());
	}

	@PostMapping("/api/couple/leave")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "leaveCouple", summary = "Leave our couple",
			description = "Ends the couple for both members: each keeps their own data and stops seeing the "
					+ "other's. A couple nobody joined is deleted with its invite.")
	@ApiResponse(responseCode = "204", description = "Left; the caller is solo now")
	@ApiResponse(responseCode = "404", description = "not_in_couple")
	public void leave(CurrentUser user) {
		this.couples.leave(user.id());
	}

}
