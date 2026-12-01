package com.ourdate.api.ping;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public liveness probe for the web client. Placeholder until real endpoints exist. */
@RestController
@RequestMapping("/api/ping")
public class PingController {

	public record PingResponse(@NotNull String status) {
	}

	@GetMapping
	@SecurityRequirements
	@Operation(operationId = "ping", summary = "Check that the API is reachable")
	public PingResponse ping() {
		return new PingResponse("ok");
	}

}
