package com.ourdate.api;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.web.context.support.WebApplicationContextUtils;

/**
 * For integration tests: a request from a signed-in user. Users are created at sign-up and the API
 * rejects tokens of unknown users, so this inserts the {@code app_user} row (if missing) before
 * attaching a token for it. To test sign-up itself, call {@code /api/auth/signup} instead.
 */
public final class TestUsers {

	private TestUsers() {
	}

	public static RequestPostProcessor signedIn(UUID id, String displayName) {
		return request -> {
			JdbcTemplate jdbc = WebApplicationContextUtils
				.getRequiredWebApplicationContext(request.getServletContext())
				.getBean(JdbcTemplate.class);
			jdbc.update("INSERT INTO app_user (id, display_name) VALUES (?, ?) ON CONFLICT (id) DO NOTHING", id,
					displayName);
			return jwt().jwt(j -> j.subject(id.toString()).claim("email", "user-" + id + "@example.com"))
				.postProcessRequest(request);
		};
	}

}
