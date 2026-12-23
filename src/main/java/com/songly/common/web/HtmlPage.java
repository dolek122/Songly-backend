package com.songly.common.web;

import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.util.HtmlUtils;

public final class HtmlPage {

	private static final String CONTENT_SECURITY_POLICY = "default-src 'none'; style-src 'unsafe-inline'; "
			+ "form-action 'self'; base-uri 'none'; frame-ancestors 'none'";

	private static final MediaType HTML_UTF8 = new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8);

	private HtmlPage() {
	}

	public static ResponseEntity<String> response(HttpStatus status, String page) {
		return ResponseEntity.status(status).contentType(HTML_UTF8)
				.header("Content-Security-Policy", CONTENT_SECURITY_POLICY).header("Referrer-Policy", "no-referrer")
				.body(page);
	}

	public static String layout(String title, String body) {
		return """
				<!doctype html>
				<html lang="pl">
				<head>
				<meta charset="utf-8">
				<meta name="viewport" content="width=device-width, initial-scale=1">
				<title>%s</title>
				<style>
				  :root { color-scheme: dark; }
				  body { margin: 0; background: #0b0f0c; color: #e8efe9;
				         font: 16px/1.55 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
				  main { max-width: 640px; margin: 0 auto; padding: 32px 16px 48px; }
				  h1 { font-size: 1.6rem; margin: 0 0 16px; }
				  h2 { font-size: 1.15rem; margin: 32px 0 8px; color: #7ee2a0; }
				  a { color: #7ee2a0; }
				  label { display: block; margin: 16px 0 6px; font-weight: 600; }
				  input[type=email] { width: 100%%; box-sizing: border-box; padding: 12px; font: inherit;
				         border-radius: 8px; border: 1px solid #3a4a3f; background: #141b16; color: inherit; }
				  button { margin-top: 12px; min-height: 48px; padding: 0 20px; font: inherit; font-weight: 600;
				         border: 0; border-radius: 24px; background: #1db954; color: #04130a; cursor: pointer; }
				  button.danger { background: #e5484d; color: #fff; }
				  .note { color: #9fb0a4; font-size: 0.92rem; }
				  table { width: 100%%; border-collapse: collapse; font-size: 0.95rem; }
				  th, td { text-align: left; vertical-align: top; padding: 8px 8px 8px 0;
				         border-bottom: 1px solid #3a4a3f; }
				  @media (max-width: 480px) {
				    .stack th { display: none; }
				    .stack tr, .stack td { display: block; }
				    .stack tr { padding: 8px 0; border-bottom: 1px solid #3a4a3f; }
				    .stack td { padding: 2px 0; border: 0; }
				    .stack td[data-label]::before { content: attr(data-label) ": "; color: #9fb0a4; }
				  }
				  .error { color: #ff8f8f; font-weight: 600; }
				</style>
				</head>
				<body>
				<main>
				%s
				</main>
				</body>
				</html>
				""".formatted(HtmlUtils.htmlEscape(title), body);
	}
}
