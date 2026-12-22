package com.songly.common.push;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;

class PushConfigTest {

	private static PushProperties withApnsKey() {
		PushProperties properties = new PushProperties();
		properties.getApns().setPrivateKey(
				Base64.getEncoder().encodeToString(Jwts.SIG.ES256.keyPair().build().getPrivate().getEncoded()));
		return properties;
	}

	private static PushMessage message(PushPlatform platform) {
		return new PushMessage("abcdef0123", platform, "Ola", "treść", Map.of("type", "POST_LIKED"));
	}

	@Test
	void onlyIosDevicesGoToApns() throws IOException {
		List<String> paths = new CopyOnWriteArrayList<>();
		HttpServer apns = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		apns.createContext("/", exchange -> {
			paths.add(exchange.getRequestURI().getPath());
			exchange.sendResponseHeaders(200, -1);
			exchange.close();
		});
		apns.start();
		try {
			PushProperties properties = withApnsKey();
			properties.getApns().setKeyId("k");
			properties.getApns().setTeamId("t");
			properties.getApns().setTopic("com.songly.app");
			properties.getApns().setBaseUrl("http://127.0.0.1:" + apns.getAddress().getPort());
			PushSender sender = new PushConfig().pushSender(properties);

			sender.send(message(PushPlatform.ANDROID));
			assertThat(paths).isEmpty();

			sender.send(message(PushPlatform.IOS));
			assertThat(paths).containsExactly("/3/device/abcdef0123");
		} finally {
			apns.stop(0);
		}
	}

	@Test
	void incompleteApnsConfigurationStopsTheStartup() {
		assertThatThrownBy(() -> new PushConfig().pushSender(withApnsKey())).isInstanceOf(IllegalStateException.class)
				.hasMessageContaining("key-id");
	}
}
