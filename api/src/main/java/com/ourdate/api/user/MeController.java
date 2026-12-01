package com.ourdate.api.user;

import java.time.Instant;
import java.util.UUID;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The signed-in user's own profile. */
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

	public MeController(UserService users) {
		this.users = users;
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

}
