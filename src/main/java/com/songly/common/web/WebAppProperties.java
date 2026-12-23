package com.songly.common.web;

import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

@ConfigurationProperties(prefix = "songly.web")
public class WebAppProperties {

	private String appUrl = "http://localhost:8081";

	public String getAppUrl() {
		return appUrl;
	}

	public void setAppUrl(String appUrl) {
		if (!StringUtils.hasText(appUrl)) {
			return;
		}
		this.appUrl = StringUtils.trimTrailingCharacter(appUrl.trim(), '/');
	}

	String origin() {
		URI uri = URI.create(appUrl);
		if (uri.getScheme() == null || uri.getHost() == null) {
			throw new IllegalStateException(
					"WEB_APP_URL musi być pełnym adresem, np. https://songly.example — jest: " + appUrl);
		}
		return uri.getScheme() + "://" + uri.getAuthority();
	}
}
