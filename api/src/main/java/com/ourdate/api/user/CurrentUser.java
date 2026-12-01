package com.ourdate.api.user;

import java.util.UUID;

/**
 * The signed-in caller. Declare it as a controller method parameter to get the current user:
 *
 * <pre>{@code
 * @GetMapping
 * ThingResponse get(CurrentUser user) { ... user.id() ... }
 * }</pre>
 *
 * Resolved from the validated JWT by {@link CurrentUserArgumentResolver} and hidden from the
 * OpenAPI spec. The {@code app_user} row with this id exists by the time a controller runs.
 *
 * @param id the Supabase auth user id ({@code app_user.id})
 * @param email the email from the token, if any. Not stored by the API.
 */
public record CurrentUser(UUID id, String email) {

}
