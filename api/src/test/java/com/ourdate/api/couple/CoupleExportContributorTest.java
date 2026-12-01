package com.ourdate.api.couple;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.ourdate.api.couple.CoupleRepository.Couple;
import com.ourdate.api.couple.CoupleRepository.Invite;
import com.ourdate.api.couple.CoupleRepository.Member;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class CoupleExportContributorTest {

	static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");

	static final UUID ANA = UUID.fromString("00000000-0000-0000-0000-00000000000a");

	static final UUID COUPLE = UUID.fromString("00000000-0000-0000-0000-0000000000c1");

	CoupleRepository repo = mock();

	CoupleExportContributor contributor = new CoupleExportContributor(repo);

	@Test
	void soloUsersHaveNoSection() {
		given(repo.findCoupleIdOf(ANA)).willReturn(Optional.empty());

		assertThat(contributor.export(ANA)).isNull();
	}

	@Test
	void exportsTheMembershipAndOwnInviteAsJson() {
		given(repo.findCoupleIdOf(ANA)).willReturn(Optional.of(COUPLE));
		given(repo.findCouple(COUPLE)).willReturn(Optional.of(new Couple(COUPLE, NOW)));
		given(repo.findMembers(COUPLE)).willReturn(List.of(new Member(ANA, 1, NOW, "Ana", null)));
		given(repo.findInviteOfCouple(COUPLE))
			.willReturn(Optional.of(new Invite("K7M2QX9P", COUPLE, ANA, NOW, NOW.plusSeconds(60))));

		String json = JsonMapper.builder().build().writeValueAsString(contributor.export(ANA));

		assertThat(json).contains("\"coupleId\":\"" + COUPLE + "\"")
			.contains("\"role\":\"creator\"")
			.contains("\"code\":\"K7M2QX9P\"")
			.contains("\"partnerDisplayName\":null");
	}

}
