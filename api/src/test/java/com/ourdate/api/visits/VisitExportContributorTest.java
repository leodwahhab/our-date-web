package com.ourdate.api.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.visits.VisitExportContributor.VisitExport;
import com.ourdate.api.visits.VisitRepository.Owner;
import com.ourdate.api.visits.VisitRepository.VisibleVisit;
import com.ourdate.api.visits.VisitRepository.Visit;
import com.ourdate.api.visits.VisitRepository.VisitPlace;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.Order;

class VisitExportContributorTest {

	@Test
	void exportsOnlyMyOwnVisits() {
		UUID ana = UUID.randomUUID();
		UUID place = UUID.randomUUID();
		Instant now = Instant.parse("2026-12-01T12:00:00Z");
		VisitRepository repo = mock(VisitRepository.class);
		Visit visit = new Visit(UUID.randomUUID(), ana, place, VisitedOn.parse("2024-03"), true, UUID.randomUUID(), 5,
				"Our spot", null, now, now);
		given(repo.findOwnedBy(ana)).willReturn(List.of(new VisibleVisit(visit,
				new VisitPlace(place, "osm", "N1", "Menta Café", 1, 2, PlaceCategory.CAFE, null),
				new Owner(ana, "Ana", null), true)));
		VisitExportContributor contributor = new VisitExportContributor(repo);

		assertThat(contributor.section()).isEqualTo("visits");
		assertThat(VisitExportContributor.class.getAnnotation(Order.class).value()).isEqualTo(110);
		assertThat(contributor.export(ana)).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
			.singleElement()
			.isInstanceOfSatisfying(VisitExport.class, e -> {
				assertThat(e.placeName()).isEqualTo("Menta Café");
				assertThat(e.visitedOn()).isEqualTo("2024-03");
				assertThat(e.withPartner()).isTrue();
				assertThat(e.rating()).isEqualTo(5);
				assertThat(e.note()).isEqualTo("Our spot");
			});
	}

}
