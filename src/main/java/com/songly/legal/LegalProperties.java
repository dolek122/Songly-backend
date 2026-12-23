package com.songly.legal;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "songly.legal")
class LegalProperties {

	private String operatorName;

	private String operatorAddress;

	private String contactEmail;

	String getOperatorName() {
		return operatorName;
	}

	void setOperatorName(String operatorName) {
		this.operatorName = operatorName;
	}

	String getOperatorAddress() {
		return operatorAddress;
	}

	void setOperatorAddress(String operatorAddress) {
		this.operatorAddress = operatorAddress;
	}

	String getContactEmail() {
		return contactEmail;
	}

	void setContactEmail(String contactEmail) {
		this.contactEmail = contactEmail;
	}
}
