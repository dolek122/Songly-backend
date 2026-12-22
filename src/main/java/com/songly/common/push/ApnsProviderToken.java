package com.songly.common.push;

import io.jsonwebtoken.Jwts;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;

class ApnsProviderToken {

	// Apple przyjmuje token do godziny, a odnawianie częściej niż co 20 minut
	// odrzuca.
	private static final Duration REFRESH_AFTER = Duration.ofMinutes(40);

	private final PrivateKey privateKey;
	private final String keyId;
	private final String teamId;
	private final Clock clock;

	private String token;
	private Instant issuedAt;

	ApnsProviderToken(String privateKeyPem, String keyId, String teamId, Clock clock) {
		this.privateKey = parse(privateKeyPem);
		this.keyId = keyId;
		this.teamId = teamId;
		this.clock = clock;
	}

	synchronized String current() {
		Instant now = clock.instant();
		if (token == null || !now.isBefore(issuedAt.plus(REFRESH_AFTER))) {
			token = Jwts.builder().header().keyId(keyId).and().issuer(teamId).issuedAt(Date.from(now))
					.signWith(privateKey, Jwts.SIG.ES256).compact();
			issuedAt = now;
		}
		return token;
	}

	private static PrivateKey parse(String pem) {
		String base64 = pem.replaceAll("-----[A-Z ]+-----", "").replace("\\n", "").replaceAll("\\s", "");
		try {
			return KeyFactory.getInstance("EC")
					.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
		} catch (GeneralSecurityException | IllegalArgumentException ex) {
			throw new IllegalStateException("songly.push.apns.private-key nie jest kluczem APNs (.p8)", ex);
		}
	}
}
