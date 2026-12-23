package com.songly.common.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.songly.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@TestPropertySource(properties = {"songly.web.app-url=https://web.songly.test/", "songly.security.rate-limit.limit=2"})
class WebCorsIntegrationTest extends AbstractIntegrationTest {

	private static final String WEB_ORIGIN = "https://web.songly.test";

	@Autowired
	private MockMvc mockMvc;

	@Test
	void preflightFromWebApp_isAllowed_withoutToken() throws Exception {
		mockMvc.perform(options("/api/v1/posts/00000000-0000-0000-0000-000000000000/likes").header("Origin", WEB_ORIGIN)
				.header("Access-Control-Request-Method", "PUT")
				.header("Access-Control-Request-Headers", "authorization,content-type")).andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", WEB_ORIGIN))
				.andExpect(header().string("Access-Control-Allow-Methods", containsString("PUT")))
				.andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
	}

	@Test
	void otherOrigin_isRejected() throws Exception {
		mockMvc.perform(options("/api/v1/feed").header("Origin", "https://evil.example")
				.header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden())
				.andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
	}

	@Test
	void unauthorizedAndRateLimitedResponses_areReadableByWebApp() throws Exception {
		mockMvc.perform(get("/api/v1/feed").header("Origin", WEB_ORIGIN)).andExpect(status().isUnauthorized())
				.andExpect(header().string("Access-Control-Allow-Origin", WEB_ORIGIN));

		for (int i = 0; i < 2; i++) {
			login();
		}
		login().andExpect(status().isTooManyRequests())
				.andExpect(header().string("Access-Control-Allow-Origin", WEB_ORIGIN))
				.andExpect(header().string("Access-Control-Expose-Headers", containsString("Retry-After")));
	}

	@Test
	void requestWithoutOrigin_worksAsBefore() throws Exception {
		mockMvc.perform(get("/api/v1/feed")).andExpect(status().isUnauthorized())
				.andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
	}

	private ResultActions login() throws Exception {
		return mockMvc.perform(post("/api/v1/auth/login").header("Origin", WEB_ORIGIN).with(request -> {
			request.setRemoteAddr("203.0.113.77");
			return request;
		}).contentType(MediaType.APPLICATION_JSON).content("""
				{"email":"nobody@songly.io","password":"password123"}"""));
	}
}
