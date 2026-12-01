package com.ourdate.api.visits;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * When a visit happened, as precisely as the person remembers it: a day ({@code 2024-03-15}), a
 * month ({@code 2024-03}, "March 2024") or a year ({@code 2024}). The API speaks the ISO-8601
 * prefix form; the database stores the first day of the period plus the precision, so visits sort
 * naturally.
 *
 * @param date the first day of the period ({@code 2024-03-01} for "March 2024")
 * @param precision how much of {@code date} is meaningful
 */
public record VisitedOn(LocalDate date, Precision precision) {

	public enum Precision {

		DAY, MONTH, YEAR

	}

	/** The API form: {@code yyyy}, {@code yyyy-MM} or {@code yyyy-MM-dd}. */
	public static final String PATTERN = "^\\d{4}(-\\d{2}(-\\d{2})?)?$";

	private static final Pattern PARTS = Pattern.compile("^(\\d{4})(?:-(\\d{2})(?:-(\\d{2}))?)?$");

	public VisitedOn {
		Objects.requireNonNull(date);
		Objects.requireNonNull(precision);
		date = switch (precision) {
			case DAY -> date;
			case MONTH -> date.withDayOfMonth(1);
			case YEAR -> date.withDayOfYear(1);
		};
	}

	public static VisitedOn day(LocalDate date) {
		return new VisitedOn(date, Precision.DAY);
	}

	/**
	 * Parses the API form.
	 * @throws com.ourdate.api.error.ApiException {@code invalid_visit_date}
	 */
	public static VisitedOn parse(String value) {
		Matcher m = PARTS.matcher(value == null ? "" : value);
		if (!m.matches()) {
			throw VisitErrors.invalidVisitDate();
		}
		try {
			int year = Integer.parseInt(m.group(1));
			if (m.group(2) == null) {
				return new VisitedOn(LocalDate.of(year, 1, 1), Precision.YEAR);
			}
			int month = Integer.parseInt(m.group(2));
			if (m.group(3) == null) {
				return new VisitedOn(LocalDate.of(year, month, 1), Precision.MONTH);
			}
			return new VisitedOn(LocalDate.of(year, month, Integer.parseInt(m.group(3))), Precision.DAY);
		}
		catch (DateTimeException ex) {
			throw VisitErrors.invalidVisitDate();
		}
	}

	/** True if the period starts after {@code day}. */
	boolean startsAfter(LocalDate day) {
		return this.date.isAfter(day);
	}

	/** The API form. */
	@Override
	public String toString() {
		return switch (this.precision) {
			case DAY -> this.date.toString();
			case MONTH -> this.date.toString().substring(0, 7);
			case YEAR -> this.date.toString().substring(0, 4);
		};
	}

}
