package com.ourdate.api.user;

import java.io.IOException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs right after bearer-token authentication (see {@code SecurityConfig}) so every controller
 * can rely on the caller's {@code app_user} row existing. Deliberately not a bean, so it is not
 * also registered as a plain servlet filter.
 */
public class UserProvisioningFilter extends OncePerRequestFilter {

	private final UserProvisioner provisioner;

	public UserProvisioningFilter(UserProvisioner provisioner) {
		this.provisioner = provisioner;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication instanceof JwtAuthenticationToken token && token.isAuthenticated()) {
			this.provisioner.ensureProvisioned(token.getToken());
		}
		chain.doFilter(request, response);
	}

}
