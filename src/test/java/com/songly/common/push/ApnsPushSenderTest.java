package com.songly.common.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class ApnsPushSenderTest {

	private HttpServer server;
	private final AtomicReference<String> lastPath = new AtomicReference<>();
	private final AtomicReference<String> lastBody = new AtomicReference<>();
	private final AtomicReference<Headers> lastHeaders = new AtomicReference<>();
	private volatile int status = 200;
	private volatile String response = "";

	@BeforeEach
	void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			lastPath.set(exchange.getRequestURI().getRawPath());
			lastBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
			lastHeaders.set(exchange.getRequestHeaders());
			byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
			exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
			exchange.getResponseBody().write(bytes);
			exchange.close();
		});
		server.start();
	}

	@AfterEach
	void stop() {
		server.stop(0);
	}

	private void send(String token) {
		RestClient restClient = RestClient.builder().baseUrl("http://127.0.0.1:" + server.getAddress().getPort())
				.build();
		new ApnsPushSender(restClient, "com.songly.app", () -> "provider-token").send(new PushMessage(token,
				PushPlatform.IOS, "Ola", "Polubienie Twojego posta", Map.of("type", "POST_LIKED")));
	}

	@Test
	void sendsAlertWithDataToTheDevice() {
		send("ab12CD");

		assertThat(lastPath.get()).isEqualTo("/3/device/ab12CD");
		assertThat(lastHeaders.get().getFirst("Authorization")).isEqualTo("bearer provider-token");
		assertThat(lastHeaders.get().getFirst("apns-topic")).isEqualTo("com.songly.app");
		assertThat(lastHeaders.get().getFirst("apns-push-type")).isEqualTo("alert");
		assertThat(lastBody.get()).contains("\"aps\"").contains("\"title\":\"Ola\"")
				.contains("\"body\":\"Polubienie Twojego posta\"").contains("\"type\":\"POST_LIKED\"");
	}

	@Test
	void uninstalledAppIsReportedAsInvalid() {
		status = 410;
		response = "{\"reason\":\"Unregistered\",\"timestamp\":1}";

		assertThatThrownBy(() -> send("ab12")).isInstanceOf(InvalidPushTokenException.class);
	}

	@Test
	void badDeviceTokenIsReportedAsInvalid() {
		status = 400;
		response = "{\"reason\":\"BadDeviceToken\"}";

		assertThatThrownBy(() -> send("ab12")).isInstanceOf(InvalidPushTokenException.class);
	}

	@Test
	void configurationErrorKeepsTheDeviceAndNamesTheReason() {
		status = 403;
		response = "{\"reason\":\"InvalidProviderToken\"}";

		assertThatThrownBy(() -> send("ab12")).isInstanceOf(PushDeliveryException.class)
				.hasMessageContaining("InvalidProviderToken");
	}

	@Test
	void tokenThatIsNotHexNeverReachesTheUrl() {
		assertThatThrownBy(() -> send("../../inne")).isInstanceOf(InvalidPushTokenException.class);
		assertThat(lastPath.get()).isNull();
	}
}
