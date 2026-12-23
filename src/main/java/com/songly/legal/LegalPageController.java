package com.songly.legal;

import com.songly.common.web.HtmlPage;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Hidden
@Controller
class LegalPageController {

	private final LegalPages pages;

	LegalPageController(LegalPages pages) {
		this.pages = pages;
	}

	@GetMapping(LegalDocuments.TERMS_PATH)
	ResponseEntity<String> terms() {
		return HtmlPage.response(HttpStatus.OK, pages.terms());
	}

	@GetMapping(LegalDocuments.PRIVACY_PATH)
	ResponseEntity<String> privacy() {
		return HtmlPage.response(HttpStatus.OK, pages.privacy());
	}
}
