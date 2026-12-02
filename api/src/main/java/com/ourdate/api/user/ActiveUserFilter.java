package com.ourdate.api.user;

import java.io.IOException;

import com.ourdate.api.user.ActiveUserCheck.AccountGoneException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs right after bearer-token authentication (see {@code SecurityConfig}) so every controller
 * can rely on the caller's {@code app_user} row existing. A token for a deleted account gets a
 * 401, like an expired one. Deliberately not a bean, so it is not also registered as a plain
 * servlet filter.
 */
public class ActiveUserFilter extends OncePerRequestFilter {

	static final String ACCOUNT_GONE_BODY = """
			{"status":401,"title":"Unauthorized","code":"account_not_found",\
			"detail":"This account no longer exists. Sign in again."}""";

	private final ActiveUserCheck check;

	public ActiveUserFilter(ActiveUserCheck check) {
		this.check = check;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication instanceof JwtAuthenticationToken token && token.isAuthenticated()) {
			try {
				this.check.requireActive(token.getToken());
			}
			catch (AccountGoneException ex) {
				SecurityContextHolder.clearContext();
				response.setStatus(HttpStatus.UNAUTHORIZED.value());
				response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\"");
				response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
				response.getWriter().write(ACCOUNT_GONE_BODY);
				return;
			}
		}
		chain.doFilter(request, response);
	}

}
