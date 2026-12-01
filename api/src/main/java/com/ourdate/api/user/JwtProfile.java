package com.ourdate.api.user;

import java.util.Locale;
import java.util.Map;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.util.StringUtils;

/**
 * Initial profile derived from a Supabase access token. Google sign-in puts the name and photo in
 * {@code user_metadata}; magic-link users only have an email.
 */
record JwtProfile(String displayName, String avatarUrl) {

	static final String FALLBACK_NAME = "OurDate user";

	static JwtProfile from(Jwt jwt) {
		Map<String, Object> metadata = jwt.hasClaim("user_metadata") ? jwt.getClaimAsMap("user_metadata") : Map.of();
		String name = firstText(metadata, "full_name", "name");
		if (name == null) {
			name = emailLocalPart(jwt.getClaimAsString("email"));
		}
		String displayName = truncate(name == null ? FALLBACK_NAME : name, AppUser.DISPLAY_NAME_MAX_LENGTH);
		return new JwtProfile(displayName, httpUrlOrNull(firstText(metadata, "avatar_url", "picture")));
	}

	private static String firstText(Map<String, Object> metadata, String... keys) {
		for (String key : keys) {
			if (metadata.get(key) instanceof String value && StringUtils.hasText(value)) {
				return value.strip();
			}
		}
		return null;
	}

	private static String emailLocalPart(String email) {
		if (!StringUtils.hasText(email)) {
			return null;
		}
		int at = email.indexOf('@');
		String local = (at >= 0 ? email.substring(0, at) : email).strip();
		return local.isEmpty() ? null : local;
	}

	private static String httpUrlOrNull(String url) {
		if (url == null || url.length() > AppUser.AVATAR_URL_MAX_LENGTH) {
			return null;
		}
		String lower = url.toLowerCase(Locale.ROOT);
		return lower.startsWith("https://") || lower.startsWith("http://") ? url : null;
	}

	private static String truncate(String value, int maxLength) {
		return value.length() <= maxLength ? value : value.substring(0, maxLength).strip();
	}

}
