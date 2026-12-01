package com.ourdate.api.user;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Supabase Admin API access, used only to delete a user's auth account. Bound from
 * {@code ourdate.supabase}.
 *
 * @param url the project URL, e.g. {@code https://<project-ref>.supabase.co}
 * @param serviceRoleKey the service role (secret) key. Blank: auth accounts are not deleted.
 */
@ConfigurationProperties(prefix = "ourdate.supabase")
public record SupabaseAdminProperties(String url, String serviceRoleKey) {

	boolean configured() {
		return StringUtils.hasText(this.url) && StringUtils.hasText(this.serviceRoleKey);
	}

}
