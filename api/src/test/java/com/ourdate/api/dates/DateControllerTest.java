package com.ourdate.api.dates;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.ourdate.api.config.CorsConfig;
import com.ourdate.api.config.SecurityConfig;
import com.ourdate.api.dates.DateRepository.DateRow;
import com.ourdate.api.dates.DateRepository.Note;
import com.ourdate.api.dates.DateRepository.Person;
import com.ourdate.api.dates.DateRepository.Status;
import com.ourdate.api.dates.DateRepository.StopPlace;
import com.ourdate.api.dates.DateService.DateInput;
import com.ourdate.api.dates.DateService.DateView;
import com.ourdate.api.dates.DateService.When;
import com.ourdate.api.places.provider.PlaceCategory;
import com.ourdate.api.places.provider.TravelMode;
import com.ourdate.api.user.ActiveUserCheck;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@WebMvcTest(controllers = DateController.class)
@Import({ SecurityConfig.class, CorsConfig.class })
class DateControllerTest {

	static final UUID ANA = UUID.fromString("8f6b2c4e-0d1a-4c55-9a6e-2b1f3c4d5e6f");

	static final UUID BRUNO = UUID.fromString("00000000-0000-0000-0000-00000000000b");

	static final UUID COUPLE = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

	static final UUID DATE_ID = UUID.fromString("00000000-0000-0000-0000-0000000000d1");

	static final UUID CAFE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

	static final UUID PARK = UUID.fromString("00000000-0000-0000-0000-0000000000a2");

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	static final Instant FRIDAY = Instant.parse("2026-12-04T22:00:00Z");

	@Autowired
	MockMvc mvc;

	@MockitoBean
	JwtDecoder jwtDecoder;

	@MockitoBean
	ActiveUserCheck activeUserCheck;

	@MockitoBean
	DateService dates;

	static RequestPostProcessor ana() {
		return jwt().jwt(j -> j.subject(ANA.toString()));
	}

	static DateView view(Status status, boolean awaiting) {
		DateRow row = new DateRow(DATE_ID, COUPLE, null, "Friday night", FRIDAY, status, TravelMode.WALK, ANA, BRUNO,
				NOW, NOW);
		Person ana = new Person(ANA, "Ana", null);
		Person bruno = new Person(BRUNO, "Bruno", "https://example.com/b.png");
		return new DateView(row,
				List.of(new StopPlace(CAFE, "osm", "N1", "Menta Café", -23.56, -46.65, PlaceCategory.CAFE, "Rua A, 1"),
						new StopPlace(PARK, "osm", "W2", "Ibirapuera", -23.58, -46.65, PlaceCategory.PARK, null)),
				List.of(new Note(ana, "Bring a jacket", NOW), new Note(bruno, "I'll book", NOW)), ana, bruno, awaiting);
	}

	static final String FIELDS = """
			{"title":"Friday night","startsAt":"2026-12-04T22:00:00Z","travelMode":"WALK",
			 "stopPlaceIds":["%s","%s"],"note":"Bring a jacket"}""".formatted(CAFE, PARK);

	@Test
	void requiresAToken() throws Exception {
		mvc.perform(get("/api/dates")).andExpect(status().isUnauthorized());
	}

	@Test
	void createsADateWithOrderedStopsAndNotes() throws Exception {
		given(dates.create(eq(ANA), any())).willReturn(view(Status.PLANNED, false));

		mvc.perform(post("/api/dates").with(ana()).contentType(MediaType.APPLICATION_JSON).content(FIELDS))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.id").value(DATE_ID.toString()))
			.andExpect(jsonPath("$.status").value("PLANNED"))
			.andExpect(jsonPath("$.travelMode").value("WALK"))
			.andExpect(jsonPath("$.shared").value(true))
			.andExpect(jsonPath("$.awaitingConfirmation").value(false))
			.andExpect(jsonPath("$.stops[0].position").value(0))
			.andExpect(jsonPath("$.stops[0].place.id").value(CAFE.toString()))
			.andExpect(jsonPath("$.stops[1].place.name").value("Ibirapuera"))
			.andExpect(jsonPath("$.notes[0].mine").value(true))
			.andExpect(jsonPath("$.notes[1].mine").value(false))
			.andExpect(jsonPath("$.notes[1].author.displayName").value("Bruno"))
			.andExpect(jsonPath("$.createdBy.displayName").value("Ana"))
			.andExpect(jsonPath("$.updatedBy.id").value(BRUNO.toString()));

		verify(dates).create(ANA,
				new DateInput("Friday night", FRIDAY, TravelMode.WALK, List.of(CAFE, PARK), "Bring a jacket"));
	}

	@Test
	void rejectsADateWithoutStopsOrTitle() throws Exception {
		mvc.perform(post("/api/dates").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"title":"Friday","startsAt":"2026-12-04T22:00:00Z","travelMode":"WALK","stopPlaceIds":[]}"""))
			.andExpect(status().isBadRequest());
		mvc.perform(post("/api/dates").with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("""
					{"title":"  ","startsAt":"2026-12-04T22:00:00Z","travelMode":"WALK","stopPlaceIds":["%s"]}"""
				.formatted(CAFE)))
			.andExpect(status().isBadRequest());
		verify(dates, never()).create(any(), any());
	}

	@Test
	void listsUpcomingDates() throws Exception {
		given(dates.list(ANA, When.UPCOMING)).willReturn(List.of(view(Status.PLANNED, false)));

		mvc.perform(get("/api/dates").param("when", "UPCOMING").with(ana()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.dates[0].title").value("Friday night"));
	}

	@Test
	void listsAllDatesWithoutAFilter() throws Exception {
		given(dates.list(ANA, null)).willReturn(List.of());

		mvc.perform(get("/api/dates").with(ana())).andExpect(status().isOk()).andExpect(jsonPath("$.dates").isEmpty());
	}

	@Test
	void anUnknownDateIsNotFound() throws Exception {
		given(dates.get(ANA, DATE_ID)).willThrow(DateErrors.dateNotFound());

		mvc.perform(get("/api/dates/{id}", DATE_ID).with(ana()))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value(DateErrors.DATE_NOT_FOUND));
	}

	@Test
	void editingAClosedDateConflicts() throws Exception {
		given(dates.update(eq(ANA), eq(DATE_ID), any())).willThrow(DateErrors.dateClosed());

		mvc.perform(put("/api/dates/{id}", DATE_ID).with(ana()).contentType(MediaType.APPLICATION_JSON).content(FIELDS))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(DateErrors.DATE_CLOSED));
	}

	@Test
	void replacesAndAppendsStops() throws Exception {
		given(dates.setStops(ANA, DATE_ID, List.of(PARK, CAFE))).willReturn(view(Status.PLANNED, false));
		given(dates.addStop(ANA, DATE_ID, PARK)).willReturn(view(Status.PLANNED, false));

		mvc.perform(put("/api/dates/{id}/stops", DATE_ID).with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"placeIds\":[\"%s\",\"%s\"]}".formatted(PARK, CAFE))).andExpect(status().isOk());
		mvc.perform(post("/api/dates/{id}/stops", DATE_ID).with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"placeId\":\"%s\"}".formatted(PARK))).andExpect(status().isOk());
	}

	@Test
	void confirmsWithTheLocalDay() throws Exception {
		given(dates.confirm(ANA, DATE_ID, LocalDate.of(2026, 12, 4))).willReturn(view(Status.DONE, false));

		mvc.perform(post("/api/dates/{id}/confirm", DATE_ID).with(ana())
			.contentType(MediaType.APPLICATION_JSON)
			.content("{\"visitedOn\":\"2026-12-04\"}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("DONE"));
	}

	@Test
	void confirmsWithoutABody() throws Exception {
		given(dates.confirm(eq(ANA), eq(DATE_ID), isNull())).willReturn(view(Status.DONE, false));

		mvc.perform(post("/api/dates/{id}/confirm", DATE_ID).with(ana())).andExpect(status().isOk());
	}

	@Test
	void confirmingTooEarlyConflicts() throws Exception {
		given(dates.confirm(eq(ANA), eq(DATE_ID), isNull())).willThrow(DateErrors.dateNotStarted());

		mvc.perform(post("/api/dates/{id}/confirm", DATE_ID).with(ana()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value(DateErrors.DATE_NOT_STARTED));
	}

	@Test
	void cancels() throws Exception {
		given(dates.cancel(ANA, DATE_ID)).willReturn(view(Status.CANCELLED, false));

		mvc.perform(post("/api/dates/{id}/cancel", DATE_ID).with(ana()))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value("CANCELLED"));
	}

	@Test
	void deletes() throws Exception {
		mvc.perform(delete("/api/dates/{id}", DATE_ID).with(ana())).andExpect(status().isNoContent());
		verify(dates).delete(ANA, DATE_ID);
	}

}
