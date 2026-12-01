package com.ourdate.api.visits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import com.ourdate.api.error.ApiException;
import com.ourdate.api.visits.VisitedOn.Precision;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class VisitedOnTest {

	@Test
	void parsesDaysMonthsAndYears() {
		assertThat(VisitedOn.parse("2024-03-15")).isEqualTo(new VisitedOn(LocalDate.of(2024, 3, 15), Precision.DAY));
		assertThat(VisitedOn.parse("2024-03")).isEqualTo(new VisitedOn(LocalDate.of(2024, 3, 1), Precision.MONTH));
		assertThat(VisitedOn.parse("2024")).isEqualTo(new VisitedOn(LocalDate.of(2024, 1, 1), Precision.YEAR));
	}

	@Test
	void normalizesToTheStartOfThePeriodAndPrintsTheApiForm() {
		VisitedOn march = new VisitedOn(LocalDate.of(2024, 3, 20), Precision.MONTH);
		assertThat(march.date()).isEqualTo(LocalDate.of(2024, 3, 1));
		assertThat(march).hasToString("2024-03");
		assertThat(new VisitedOn(LocalDate.of(2024, 7, 9), Precision.YEAR)).hasToString("2024");
		assertThat(VisitedOn.day(LocalDate.of(2024, 7, 9))).hasToString("2024-07-09");
	}

	@ParameterizedTest
	@ValueSource(strings = { "2024-02-30", "2024-13", "2024-00", "24-03", "2024/03", "", "march" })
	void rejectsDatesThatDontExist(String value) {
		assertThatThrownBy(() -> VisitedOn.parse(value)).isInstanceOfSatisfying(ApiException.class,
				ex -> assertThat(ex.code()).isEqualTo(VisitErrors.INVALID_VISIT_DATE));
	}

}
