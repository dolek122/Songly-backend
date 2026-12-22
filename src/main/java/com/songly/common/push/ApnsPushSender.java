package com.songly.common.push;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class ApnsPushSender implements PushSender {

	private static final Pattern DEVICE_TOKEN = Pattern.compile("[0-9a-fA-F]+");

	private static final int GONE = 410;

	private final RestClient restClient;
	private final String topic;
	private final Supplier<String> providerToken;

	ApnsPushSender(RestClient restClient, String topic, Supplier<String> providerToken) {
		this.restClient = restClient;
		this.topic = topic;
		this.providerToken = providerToken;
	}

	@Override
	public void send(PushMessage message) {
		// Token podaje klient, a tu trafia do ścieżki URL.
		if (!DEVICE_TOKEN.matcher(message.token()).matches()) {
			throw new InvalidPushTokenException("To nie jest token APNs");
		}
		Map<String, Object> body = new HashMap<>(message.data());
		body.put("aps", Map.of("alert", Map.of("title", message.title(), "body", message.body()), "sound", "default"));
		try {
			restClient.post().uri("/3/device/{token}", message.token())
					.header("Authorization", "bearer " + providerToken.get()).header("apns-topic", topic)
					.header("apns-push-type", "alert").header("apns-priority", "10")
					.contentType(MediaType.APPLICATION_JSON).body(body).retrieve()
					.onStatus(HttpStatusCode::isError, (request, response) -> {
						throw failure(response.getStatusCode(), readBody(response.getBody()));
					}).toBodilessEntity();
		} catch (ResourceAccessException ex) {
			throw new PushDeliveryException("APNs nie odpowiedział", ex);
		}
	}

	private static RuntimeException failure(HttpStatusCode status, String body) {
		if (status.value() == GONE || body.contains("\"BadDeviceToken\"")) {
			return new InvalidPushTokenException("APNs nie zna tego urządzenia");
		}
		return new PushDeliveryException("APNs odrzucił wiadomość: HTTP " + status.value() + " " + body);
	}

	private static String readBody(InputStream stream) {
		try {
			return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException ex) {
			return "";
		}
	}
}
