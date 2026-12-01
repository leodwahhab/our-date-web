package com.ourdate.api.user;

import java.time.Instant;
import java.util.UUID;

import com.ourdate.api.user.SupabaseAdminClient.AuthUserDeletionException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own profile and account. */
@RestController
@RequestMapping("/api/me")
public class MeController {

	public record MeResponse(@NotNull UUID id, @NotNull String displayName,
			@Schema(description = "Profile photo (from Google). Absent: show initials.") String avatarUrl,
			@Schema(description = "Email from the access token. Not stored by the API.") String email,
			@NotNull Instant createdAt) {

		static MeResponse of(AppUser user, CurrentUser current) {
			return new MeResponse(user.getId(), user.getDisplayName(), user.getAvatarUrl(), current.email(),
					user.getCreatedAt());
		}

	}

	public record UpdateMeRequest(
			@NotNull @NotBlank @Size(max = AppUser.DISPLAY_NAME_MAX_LENGTH) String displayName) {
	}

	private final UserService users;

	private final AccountDeletionService accountDeletion;

	public MeController(UserService users, AccountDeletionService accountDeletion) {
		this.users = users;
		this.accountDeletion = accountDeletion;
	}

	@GetMapping
	@Operation(operationId = "getMe", summary = "Get the signed-in user's profile")
	public MeResponse get(CurrentUser current) {
		return MeResponse.of(this.users.get(current.id()), current);
	}

	@PatchMapping
	@Operation(operationId = "updateMe", summary = "Change the signed-in user's display name")
	public MeResponse update(CurrentUser current, @Valid @RequestBody UpdateMeRequest request) {
		return MeResponse.of(this.users.updateDisplayName(current.id(), request.displayName()), current);
	}

	@DeleteMapping
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(operationId = "deleteMe", summary = "Delete my account and data",
			description = "Leaves the couple first, then erases the user's data and their sign-in account. "
					+ "Safe to retry.")
	@ApiResponse(responseCode = "204", description = "Deleted")
	@ApiResponse(responseCode = "502",
			description = "Data erased, but the sign-in account could not be deleted. Retry.")
	public void delete(CurrentUser current) {
		this.accountDeletion.deleteAccount(current.id());
	}

	@ExceptionHandler(AuthUserDeletionException.class)
	ProblemDetail authUserDeletionFailed(AuthUserDeletionException ex) {
		return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
				"Your data was deleted, but your sign-in account could not be removed. Please try again.");
	}

}
