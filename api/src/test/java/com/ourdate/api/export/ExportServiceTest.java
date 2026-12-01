package com.ourdate.api.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

class ExportServiceTest {

	static final UUID USER = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	@SuppressWarnings("unchecked")
	ObjectProvider<ExportContributor> contributors = mock(ObjectProvider.class);

	ExportService service = new ExportService(contributors, Clock.fixed(NOW, ZoneOffset.UTC));

	static ExportContributor contributor(String section, Object data) {
		return new ExportContributor() {
			@Override
			public String section() {
				return section;
			}

			@Override
			public Object export(UUID userId) {
				assertThat(userId).isEqualTo(USER);
				return data;
			}
		};
	}

	@Test
	void collectsSectionsInOrderAndSkipsEmptyOnes() {
		given(contributors.orderedStream()).willReturn(Stream.of(contributor("profile", Map.of("displayName", "Ana")),
				contributor("couple", null), contributor("visits", List.of())));

		ExportService.DataExport export = service.export(USER);

		assertThat(export.format()).isEqualTo("ourdate-export/1");
		assertThat(export.exportedAt()).isEqualTo(NOW);
		assertThat(export.sections()).containsOnlyKeys("profile", "visits");
		assertThat(export.sections().keySet()).containsExactly("profile", "visits");
	}

	@Test
	void rejectsDuplicateSections() {
		given(contributors.orderedStream())
			.willReturn(Stream.of(contributor("places", List.of()), contributor("places", List.of())));

		assertThatThrownBy(() -> service.export(USER)).isInstanceOf(IllegalStateException.class)
			.hasMessageContaining("places");
	}

}
