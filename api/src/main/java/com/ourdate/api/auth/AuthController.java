package com.ourdate.api.auth;

import java.time.Instant;

import com.ourdate.api.auth.AccessTokenIssuer.AccessToken;
import com.ourdate.api.user.AppUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Sign-up and sign-in. Public endpoints; both answer with an access token. */
@RestController
@RequestMapping("/api/auth")
@SecurityRequirements
public class AuthController {

	public record SignUpRequest(
			@NotBlank @Email @Size(max = UserCredential.EMAIL_MAX_LENGTH) String email,
			@NotNull @Size(min = AuthService.PASSWORD_MIN_LENGTH, max = AuthService.PASSWORD_MAX_BYTES) String password,
			@Schema(description = "Optional. Defaults to the part of the email before the @.")
			@Size(max = AppUser.DISPLAY_NAME_MAX_LENGTH) String displayName) {
	}

	public record SignInRequest(@NotBlank String email, @NotBlank String password) {
	}

	public record TokenResponse(
			@NotNull @Schema(description = "Send as \"Authorization: Bearer <accessToken>\".") String accessToken,
			@NotNull @Schema(description = "When the token stops working; sign in again then.") Instant expiresAt) {

		static TokenResponse of(AccessToken token) {
			return new TokenResponse(token.value(), token.expiresAt());
		}

	}

	private final AuthService auth;

	public AuthController(AuthService auth) {
		this.auth = auth;
	}

	@PostMapping("/signup")
	@ResponseStatus(HttpStatus.CREATED)
	@Operation(operationId = "signUp", summary = "Create an account and sign in")
	@ApiResponse(responseCode = "201", description = "Account created")
	@ApiResponse(responseCode = "409", description = "email_taken")
	public TokenResponse signUp(@Valid @RequestBody SignUpRequest request) {
		return TokenResponse.of(this.auth.signUp(request.email(), request.password(), request.displayName()));
	}

	@PostMapping("/login")
	@Operation(operationId = "signIn", summary = "Sign in with email and password")
	@ApiResponse(responseCode = "200", description = "Signed in")
	@ApiResponse(responseCode = "401", description = "invalid_credentials")
	@ApiResponse(responseCode = "429", description = "too_many_attempts")
	public TokenResponse signIn(@Valid @RequestBody SignInRequest request) {
		return TokenResponse.of(this.auth.signIn(request.email(), request.password()));
	}

}
