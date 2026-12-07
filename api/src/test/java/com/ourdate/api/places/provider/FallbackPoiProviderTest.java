package com.ourdate.api.places.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class FallbackPoiProviderTest {

	static final BoundingBox BOX = new BoundingBox(0, 0, 1, 1);

	static final ProviderPlace PLACE = new ProviderPlace(new PlaceRef("osm", "N1"), "A", new LatLon(0.5, 0.5),
			PlaceCategory.CAFE, null);

	PoiProvider first = mock(PoiProvider.class);

	PoiProvider second = mock(PoiProvider.class);

	FallbackPoiProvider provider = new FallbackPoiProvider(List.of(first, second));

	@Test
	void usesTheFirstProviderWhenItAnswers() {
		given(first.findPois(any(), any(), anyInt())).willReturn(List.of(PLACE));

		assertThat(provider.findPois(BOX, PlaceCategory.CAFE, 10)).containsExactly(PLACE);

		verifyNoInteractions(second);
	}

	@Test
	void anEmptyAnswerIsAnAnswer() {
		given(first.findPois(any(), any(), anyInt())).willReturn(List.of());

		assertThat(provider.findPois(BOX, PlaceCategory.CAFE, 10)).isEmpty();

		verifyNoInteractions(second);
	}

	@Test
	void fallsBackWhenTheFirstFails() {
		given(first.findPois(any(), any(), anyInt())).willThrow(new ProviderException("down"));
		given(second.findPois(any(), any(), anyInt())).willReturn(List.of(PLACE));

		assertThat(provider.findPois(BOX, PlaceCategory.CAFE, 10)).containsExactly(PLACE);
	}

	@Test
	void failsWhenAllFail() {
		given(first.findPois(any(), any(), anyInt())).willThrow(new ProviderException("one"));
		given(second.findPois(any(), any(), anyInt())).willThrow(new ProviderException("two"));

		assertThatThrownBy(() -> provider.findPois(BOX, PlaceCategory.CAFE, 10)).isInstanceOf(ProviderException.class)
			.hasMessage("two");
		verify(first).findPois(BOX, PlaceCategory.CAFE, 10);
	}


	@Test
	void logsTheFailureAndWhoAnsweredAfterIt(CapturedOutput output) {
		given(first.findPois(any(), any(), anyInt())).willThrow(new ProviderException("Google Nearby Search failed (HTTP 429)"));
		given(second.findPois(any(), any(), anyInt())).willReturn(List.of(PLACE));

		provider.findPois(BOX, PlaceCategory.CAFE, 10);

		assertThat(output).contains("WARN").contains("POIs CAFE:").contains("failed after").contains("HTTP 429");
		assertThat(output).contains("(1/2) failed after").contains("trying ").contains(" next");
		assertThat(output).contains("INFO").contains("(2/2) answered with 1 places").contains("(fallback after 1 failed)");
	}

	@Test
	void logsWhenEveryProviderFailed(CapturedOutput output) {
		given(first.findPois(any(), any(), anyInt())).willThrow(new ProviderException("one"));
		given(second.findPois(any(), any(), anyInt())).willThrow(new ProviderException("two"));

		assertThatThrownBy(() -> provider.findPois(BOX, PlaceCategory.BAR, 10));

		assertThat(output).contains("POIs BAR: every provider failed");
		assertThat(output).contains("(2/2) failed after").contains("two; no provider left");
	}

	static class TestPoiProvider implements PoiProvider {

		@Override
		public List<ProviderPlace> findPois(BoundingBox box, PlaceCategory category, int limit) {
			return List.of();
		}

	}

	@Test
	void namesTheChainForLogs() {
		assertThat(FallbackPoiProvider.name(new TestPoiProvider())).isEqualTo("Test");
		assertThat(new FallbackPoiProvider(List.of(new TestPoiProvider(), new TestPoiProvider())))
			.hasToString("Test → Test");
	}

}
