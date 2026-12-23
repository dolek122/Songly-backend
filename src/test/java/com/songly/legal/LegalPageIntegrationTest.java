package com.songly.legal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.songly.AbstractIntegrationTest;
import java.time.Duration;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.env.Environment;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class LegalPageIntegrationTest extends AbstractIntegrationTest {

	private static final Pattern INTERNAL_LINK = Pattern.compile("href=\"(/[^\"]*)\"");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private Environment environment;

	@Test
	void documentsArePublicHtmlWithoutCookies() throws Exception {
		for (String path : new String[]{LegalDocuments.TERMS_PATH, LegalDocuments.PRIVACY_PATH}) {
			mockMvc.perform(get(path)).andExpect(status().isOk())
					.andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML))
					.andExpect(header().string("Content-Security-Policy", containsString("default-src 'none'")))
					.andExpect(header().doesNotExist("Set-Cookie")).andExpect(cookie().doesNotExist("JSESSIONID"));
		}
	}

	@Test
	void linksBetweenPagesWork() throws Exception {
		for (String path : new String[]{LegalDocuments.TERMS_PATH, LegalDocuments.PRIVACY_PATH, "/account-deletion"}) {
			Matcher links = INTERNAL_LINK.matcher(page(path));
			assertThat(links.find()).as("Strona %s linkuje do pozostałych", path).isTrue();
			do {
				mockMvc.perform(get(links.group(1))).andExpect(status().isOk());
			} while (links.find());
		}
	}

	@Test
	void retentionPeriodsInThePolicyMatchTheConfiguration() throws Exception {
		String privacy = page(LegalDocuments.PRIVACY_PATH);

		assertThat(configured("songly.security.jwt.refresh-token-ttl")).isEqualTo(Duration.ofDays(30));
		assertThat(configured("songly.security.session-cleanup.retention")).isEqualTo(Duration.ofDays(7));
		assertThat(privacy).contains("30 dni bez odświeżenia, a potem jeszcze 7 dni");

		assertThat(configured("songly.security.registration.ttl")).isEqualTo(Duration.ofHours(24));
		assertThat(privacy).contains("<td>Niepotwierdzona rejestracja</td><td>24 godziny</td>");

		assertThat(configured("songly.content.post-image.pending-ttl")).isEqualTo(Duration.ofHours(24));
		assertThat(privacy).contains("nieopublikowane</td><td>24 godziny</td>");

		assertThat(configured("songly.security.rate-limit.window")).isEqualTo(Duration.ofMinutes(1));
		assertThat(privacy).contains("<td>1 minuta</td>");

		assertThat(configured("songly.auth.login.account-window")).isEqualTo(Duration.ofMinutes(15));
		assertThat(privacy).contains("<td>15 minut</td>");

		assertThat(configured("songly.now-playing.cache-ttl")).isLessThan(Duration.ofMinutes(1));
		assertThat(privacy).contains("Ostatni utwór pamiętamy krócej niż minutę");
	}

	@Test
	void reportLimitsInTheTermsMatchTheConfiguration() throws Exception {
		assertThat(environment.getProperty("songly.content.report.limit")).isEqualTo("20");
		assertThat(configured("songly.content.report.window")).isEqualTo(Duration.ofHours(1));
		assertThat(configured("songly.content.report.history-window")).isEqualTo(Duration.ofDays(90));

		assertThat(page(LegalDocuments.TERMS_PATH)).contains("W ciągu godziny można wysłać do 20 zgłoszeń")
				.containsPattern("z ostatnich\\s+90 dni").contains("id=\"bezpieczenstwo-dzieci\"");
	}

	private Duration configured(String property) {
		return environment.getRequiredProperty(property, Duration.class);
	}

	private String page(String path) throws Exception {
		return mockMvc.perform(get(path)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}
}
