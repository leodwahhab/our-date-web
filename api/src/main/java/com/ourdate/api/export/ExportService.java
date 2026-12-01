package com.ourdate.api.export;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds the user's data export from every {@link ExportContributor}. */
@Service
public class ExportService {

	/** Bump when an existing section changes shape incompatibly. Adding sections is compatible. */
	public static final String FORMAT = "ourdate-export/1";

	public record DataExport(String format, Instant exportedAt, Map<String, Object> sections) {
	}

	private final ObjectProvider<ExportContributor> contributors;

	private final Clock clock;

	public ExportService(ObjectProvider<ExportContributor> contributors, Clock clock) {
		this.contributors = contributors;
		this.clock = clock;
	}

	@Transactional(readOnly = true)
	public DataExport export(UUID userId) {
		Map<String, Object> sections = new LinkedHashMap<>();
		this.contributors.orderedStream().forEach(contributor -> {
			if (sections.containsKey(contributor.section())) {
				throw new IllegalStateException("Two export contributors use section " + contributor.section());
			}
			Object data = contributor.export(userId);
			if (data != null) {
				sections.put(contributor.section(), data);
			}
		});
		return new DataExport(FORMAT, this.clock.instant(), sections);
	}

}
