package com.songly.common.push;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "songly.push")
class PushProperties {

	private String provider = "log";

	private String fcmCredentialsJson;

	private String fcmBaseUrl = "https://fcm.googleapis.com";

	private final Apns apns = new Apns();

	Apns getApns() {
		return apns;
	}

	String getProvider() {
		return provider;
	}

	void setProvider(String provider) {
		this.provider = provider;
	}

	String getFcmCredentialsJson() {
		return fcmCredentialsJson;
	}

	void setFcmCredentialsJson(String fcmCredentialsJson) {
		this.fcmCredentialsJson = fcmCredentialsJson;
	}

	String getFcmBaseUrl() {
		return fcmBaseUrl;
	}

	void setFcmBaseUrl(String fcmBaseUrl) {
		this.fcmBaseUrl = fcmBaseUrl;
	}

	static class Apns {

		private String privateKey;

		private String keyId;

		private String teamId;

		private String topic;

		private String baseUrl = "https://api.push.apple.com";

		String getPrivateKey() {
			return privateKey;
		}

		void setPrivateKey(String privateKey) {
			this.privateKey = privateKey;
		}

		String getKeyId() {
			return keyId;
		}

		void setKeyId(String keyId) {
			this.keyId = keyId;
		}

		String getTeamId() {
			return teamId;
		}

		void setTeamId(String teamId) {
			this.teamId = teamId;
		}

		String getTopic() {
			return topic;
		}

		void setTopic(String topic) {
			this.topic = topic;
		}

		String getBaseUrl() {
			return baseUrl;
		}

		void setBaseUrl(String baseUrl) {
			this.baseUrl = baseUrl;
		}
	}
}
