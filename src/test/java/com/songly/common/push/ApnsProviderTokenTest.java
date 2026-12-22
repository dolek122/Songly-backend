package com.songly.common.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import java.security.KeyPair;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class ApnsProviderTokenTest {

	private static final KeyPair KEYS = Jwts.SIG.ES256.keyPair().build();

	private static class MovableClock extends Clock {

		private Instant now = Instant.parse("2026-01-01T12:00:00Z");

		@Override
		public Instant instant() {
			return now;
		}

		@Override
		public ZoneId getZone() {
			return ZoneOffset.UTC;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}
	}

	private static String pem() {
		return "-----BEGIN PRIVATE KEY-----\n"
				+ Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(KEYS.getPrivate().getEncoded())
				+ "\n-----END PRIVATE KEY-----\n";
	}

	@Test
	void signsWithEs256AndIdentifiesKeyAndTeam() {
		MovableClock clock = new MovableClock();

		Jws<Claims> jws = Jwts.parser().verifyWith((java.security.PublicKey) KEYS.getPublic()).build()
				.parseSignedClaims(new ApnsProviderToken(pem(), "KEY123", "TEAM123", clock).current());

		assertThat(jws.getHeader().getAlgorithm()).isEqualTo("ES256");
		assertThat(jws.getHeader().getKeyId()).isEqualTo("KEY123");
		assertThat(jws.getPayload().getIssuer()).isEqualTo("TEAM123");
		assertThat(jws.getPayload().getIssuedAt().toInstant()).isEqualTo(clock.now);
	}

	@Test
	void keyPastedInOneLineWithEscapedNewlinesWorks() {
		String oneLine = pem().replace("\n", "\\n");

		assertThat(new ApnsProviderToken(oneLine, "k", "t", Clock.systemUTC()).current()).isNotBlank();
	}

	@Test
	void tokenIsReusedAndRefreshedBeforeAppleRejectsIt() {
		MovableClock clock = new MovableClock();
		ApnsProviderToken token = new ApnsProviderToken(pem(), "k", "t", clock);
		String first = token.current();

		clock.now = clock.now.plus(Duration.ofMinutes(39));
		assertThat(token.current()).isEqualTo(first);

		clock.now = clock.now.plus(Duration.ofMinutes(1));
		assertThat(token.current()).isNotEqualTo(first);
	}

	@Test
	void garbageKeyFailsAtStartup() {
		assertThatThrownBy(() -> new ApnsProviderToken("to nie klucz", "k", "t", Clock.systemUTC()))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("apns.private-key");
	}
}
