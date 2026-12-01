package com.ourdate.api.couple;

import java.security.SecureRandom;
import java.util.Locale;
import java.util.random.RandomGenerator;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * Invite codes: 8 characters from an alphabet without look-alikes (no 0/O, 1/I/L), e.g.
 * {@code K7M2QX9P}. People may type them with spaces, dashes or in lower case.
 */
@Component
public class InviteCodes {

	static final String ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";

	static final int LENGTH = 8;

	private final RandomGenerator random;

	@Autowired
	public InviteCodes() {
		this(new SecureRandom());
	}

	InviteCodes(RandomGenerator random) {
		this.random = random;
	}

	public String next() {
		StringBuilder code = new StringBuilder(LENGTH);
		for (int i = 0; i < LENGTH; i++) {
			code.append(ALPHABET.charAt(this.random.nextInt(ALPHABET.length())));
		}
		return code.toString();
	}

	/**
	 * Canonical form of what someone typed or pasted: upper case without spaces or dashes.
	 * @return the code, or {@code null} if it can't be a valid code
	 */
	public static String normalize(String input) {
		if (input == null) {
			return null;
		}
		String code = input.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
		if (code.length() != LENGTH) {
			return null;
		}
		for (int i = 0; i < code.length(); i++) {
			if (ALPHABET.indexOf(code.charAt(i)) < 0) {
				return null;
			}
		}
		return code;
	}

}
