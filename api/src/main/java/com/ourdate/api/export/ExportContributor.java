package com.ourdate.api.export;

import java.util.UUID;

/**
 * Extension point for "Download my data" ({@code GET /api/me/export}). Each feature implements
 * it as a bean and adds one section of the JSON export:
 *
 * <pre>{@code
 * @Component
 * @Order(300)
 * class VisitExportContributor implements ExportContributor {
 *     public String section() { return "visits"; }
 *     public Object export(UUID userId) { return visits.findAllOwnedBy(userId).stream().map(...).toList(); }
 * }
 * }</pre>
 *
 * Rules:
 * <ul>
 * <li>Export only data the user owns or wrote, never the partner's (e.g. visits: the user's own,
 * notes: their own; dates: the couple's dates, with only their own notes).</li>
 * <li>Return plain records, lists and maps that Jackson can serialize. {@code null} omits the
 * section. Section names are unique, lower camel case.</li>
 * <li>Contributors run in {@code @Order} order inside one read-only transaction. Taken: profile (0),
 * couple (10), places (100), visits (110), dates (120). Use 100 and up.</li>
 * </ul>
 */
public interface ExportContributor {

	/** The key of this section in {@code sections}, e.g. {@code "places"}. */
	String section();

	/** The user's data for this section, or {@code null} to leave it out. */
	Object export(UUID userId);

}
