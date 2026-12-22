package com.songly.common.push;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(PushProperties.class)
class PushConfig {

	private static final String FCM_SCOPE = "https://www.googleapis.com/auth/firebase.messaging";

	private static final Logger log = LoggerFactory.getLogger(PushConfig.class);

	@Bean
	PushSender pushSender(PushProperties properties) {
		PushSender android = androidSender(properties);
		PushSender ios = iosSender(properties.getApns());
		return message -> (message.platform() == PushPlatform.IOS ? ios : android).send(message);
	}

	private static PushSender androidSender(PushProperties properties) {
		if (!"fcm".equalsIgnoreCase(properties.getProvider())) {
			return new LoggingPushSender();
		}
		String json = properties.getFcmCredentialsJson();
		if (json == null || json.isBlank()) {
			throw new IllegalStateException("songly.push.provider=fcm wymaga songly.push.fcm-credentials-json — bez "
					+ "tego aplikacja wystartowałaby bez działającej wysyłki pushy");
		}
		ServiceAccountCredentials credentials = serviceAccount(json);
		GoogleCredentials scoped = credentials.createScoped(List.of(FCM_SCOPE));
		return new FcmPushSender(restClient(properties.getFcmBaseUrl()), credentials.getProjectId(),
				() -> accessToken(scoped));
	}

	private static PushSender iosSender(PushProperties.Apns apns) {
		if (isBlank(apns.getPrivateKey())) {
			log.info("Pushe na iOS wyłączone: brak songly.push.apns.private-key");
			return new LoggingPushSender();
		}
		if (isBlank(apns.getKeyId()) || isBlank(apns.getTeamId()) || isBlank(apns.getTopic())) {
			throw new IllegalStateException("songly.push.apns.private-key wymaga też songly.push.apns.key-id, team-id "
					+ "i topic — bez nich APNs odrzuciłby każdy push");
		}
		ApnsProviderToken token = new ApnsProviderToken(apns.getPrivateKey(), apns.getKeyId(), apns.getTeamId(),
				Clock.systemUTC());
		return new ApnsPushSender(restClient(apns.getBaseUrl()), apns.getTopic(), token::current);
	}

	// Klient JDK domyślnie negocjuje HTTP/2, którego wymaga APNs.
	private static RestClient restClient(String baseUrl) {
		HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(Duration.ofSeconds(5));
		return RestClient.builder().baseUrl(baseUrl).requestFactory(requestFactory).build();
	}

	private static boolean isBlank(String value) {
		return value == null || value.isBlank();
	}

	private static ServiceAccountCredentials serviceAccount(String json) {
		try {
			return ServiceAccountCredentials
					.fromStream(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));
		} catch (IOException ex) {
			throw new IllegalStateException("songly.push.fcm-credentials-json nie jest kluczem konta serwisowego", ex);
		}
	}

	private static String accessToken(GoogleCredentials credentials) {
		try {
			credentials.refreshIfExpired();
			return credentials.getAccessToken().getTokenValue();
		} catch (IOException ex) {
			throw new PushDeliveryException("Nie udało się pobrać tokenu OAuth dla FCM", ex);
		}
	}
}
