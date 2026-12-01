package com.ourdate.api.couple;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class InviteCodesTest {

	InviteCodes codes = new InviteCodes();

	@Test
	void generatesEightUnambiguousCharacters() {
		Set<String> seen = new HashSet<>();
		for (int i = 0; i < 200; i++) {
			String code = codes.next();
			assertThat(code).hasSize(8).matches("[ABCDEFGHJKMNPQRSTUVWXYZ23456789]+");
			assertThat(InviteCodes.normalize(code)).isEqualTo(code);
			seen.add(code);
		}
		assertThat(seen).hasSizeGreaterThan(195);
	}

	@ParameterizedTest
	@CsvSource({ "K7M2QX9P,K7M2QX9P", "k7m2qx9p,K7M2QX9P", "'K7M2-QX9P',K7M2QX9P", "' k7m2 qx9p ',K7M2QX9P" })
	void normalizesWhatPeopleType(String input, String expected) {
		assertThat(InviteCodes.normalize(input)).isEqualTo(expected);
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "K7M2QX9", "K7M2QX9PP", "K7M2QX0P", "K7M2QXIP", "K7M2QX9!", "../../../x" })
	void rejectsWhatCantBeACode(String input) {
		assertThat(InviteCodes.normalize(input)).isNull();
	}

}
