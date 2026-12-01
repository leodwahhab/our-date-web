package com.ourdate.api.config;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI metadata. Every operation requires the bearer token unless it is annotated with
 * an empty {@code @SecurityRequirements} (and listed in {@link SecurityConfig#PUBLIC_PATHS}).
 *
 * <p>Error responses: declare them with {@code @ApiResponse(responseCode = "409", description =
 * "<error code>: ...")} and no content. {@link #problemResponses()} gives every 4xx/5xx response the
 * {@code ApiProblem} body ({@code application/problem+json}, see
 * {@link com.ourdate.api.error.ApiException}).
 */
@Configuration(proxyBeanMethods = false)
public class OpenApiConfig {

	public static final String BEARER_AUTH = "bearerAuth";

	public static final String API_PROBLEM = "ApiProblem";

	@Bean
	OpenAPI openApi() {
		return new OpenAPI()
			.info(new Info().title("OurDate API").version("v1"))
			.components(new Components().addSecuritySchemes(BEARER_AUTH,
					new SecurityScheme().type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
			.addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
	}

	@Bean
	OpenApiCustomizer problemResponses() {
		return openApi -> {
			Schema<?> problem = new ObjectSchema()
				.description("RFC 9457 problem detail. `code` is a stable, machine-readable error code.")
				.properties(Map.of("status", new IntegerSchema(), "title", new StringSchema(), "detail",
						new StringSchema(), "code", new StringSchema(), "type", new StringSchema(), "instance",
						new StringSchema()));
			problem.setRequired(List.of("status"));
			openApi.getComponents().addSchemas(API_PROBLEM, problem);
			Content content = new Content().addMediaType("application/problem+json",
					new MediaType().schema(new Schema<>().$ref("#/components/schemas/" + API_PROBLEM)));
			if (openApi.getPaths() == null) {
				return;
			}
			openApi.getPaths()
				.values()
				.forEach(path -> path.readOperations()
					.forEach(operation -> operation.getResponses().forEach((status, response) -> {
						if (status.startsWith("4") || status.startsWith("5")) {
							response.setContent(content);
						}
					})));
		};
	}

}
