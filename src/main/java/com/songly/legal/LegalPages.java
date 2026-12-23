package com.songly.legal;

import com.songly.common.config.DevSecrets;
import com.songly.common.web.HtmlPage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

@Component
@EnableConfigurationProperties(LegalProperties.class)
class LegalPages {

	private static final DateTimeFormatter EFFECTIVE_DATE = DateTimeFormatter.ofPattern("d MMMM yyyy",
			Locale.forLanguageTag("pl"));

	private final String terms;
	private final String privacy;

	LegalPages(LegalProperties properties,
			@Value("${" + DevSecrets.PRODUCTION_REQUIRED_PROPERTY + ":false}") boolean productionRequired) {
		Map<String, String> operator = new LinkedHashMap<>();
		operator.put("LEGAL_OPERATOR_NAME", properties.getOperatorName());
		operator.put("LEGAL_OPERATOR_ADDRESS", properties.getOperatorAddress());
		operator.put("LEGAL_CONTACT_EMAIL", properties.getContactEmail());

		List<String> missing = operator.entrySet().stream()
				.filter(entry -> entry.getValue() == null || entry.getValue().isBlank()).map(Map.Entry::getKey)
				.toList();
		if (productionRequired && !missing.isEmpty()) {
			throw new IllegalStateException("Regulamin i polityka prywatności muszą podawać, kto prowadzi serwis. "
					+ "Ustaw zmienne środowiskowe: " + String.join(", ", missing));
		}
		missing.forEach(name -> operator.put(name, "[nie ustawiono: " + name + "]"));

		this.terms = render("terms.html", "Regulamin — Songly", operator);
		this.privacy = render("privacy.html", "Polityka prywatności — Songly", operator);
	}

	String terms() {
		return terms;
	}

	String privacy() {
		return privacy;
	}

	private static String render(String file, String title, Map<String, String> operator) {
		String body = read(file).replace("{{EFFECTIVE_DATE}}",
				LocalDate.parse(LegalDocuments.TERMS_VERSION).format(EFFECTIVE_DATE));
		for (Map.Entry<String, String> value : operator.entrySet()) {
			body = body.replace("{{" + value.getKey() + "}}", HtmlUtils.htmlEscape(value.getValue().strip()));
		}
		return HtmlPage.layout(title, body);
	}

	private static String read(String file) {
		try {
			return new ClassPathResource("legal/" + file).getContentAsString(StandardCharsets.UTF_8);
		} catch (IOException ex) {
			throw new UncheckedIOException(ex);
		}
	}
}
