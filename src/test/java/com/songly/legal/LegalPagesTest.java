package com.songly.legal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class LegalPagesTest {

	private static LegalProperties operator(String name, String address, String email) {
		LegalProperties properties = new LegalProperties();
		properties.setOperatorName(name);
		properties.setOperatorAddress(address);
		properties.setContactEmail(email);
		return properties;
	}

	@Test
	void bothDocumentsNameTheOperator_andLeaveNoPlaceholders() {
		LegalPages pages = new LegalPages(
				operator("Jan <Test>", "ul. Testowa 1, 00-001 Warszawa", "kontakt@example.com"), true);

		for (String page : new String[]{pages.terms(), pages.privacy()}) {
			assertThat(page).contains("Jan &lt;Test&gt;, ul. Testowa 1, 00-001 Warszawa")
					.contains("mailto:kontakt@example.com").contains("Obowiązuje od 23 grudnia 2026")
					.doesNotContain("{{").doesNotContain("nie ustawiono");
		}
	}

	@Test
	void production_refusesToStartWithoutOperatorDetails() {
		assertThatThrownBy(() -> new LegalPages(operator("Jan Test", " ", null), true))
				.isInstanceOf(IllegalStateException.class).hasMessageContaining("LEGAL_OPERATOR_ADDRESS")
				.hasMessageContaining("LEGAL_CONTACT_EMAIL").hasMessageNotContaining("LEGAL_OPERATOR_NAME");
	}

	@Test
	void locally_missingDetailsAreVisibleOnThePage() {
		LegalPages pages = new LegalPages(operator(null, null, null), false);

		assertThat(pages.privacy()).contains("[nie ustawiono: LEGAL_OPERATOR_NAME]");
	}
}
