package com.songly.nowplaying;

enum ConnectClient {

	APP(""), WEB("web.");

	private final String statePrefix;

	ConnectClient(String statePrefix) {
		this.statePrefix = statePrefix;
	}

	String markState(String token) {
		return statePrefix + token;
	}

	static ConnectClient ofState(String state) {
		return state.startsWith(WEB.statePrefix) ? WEB : APP;
	}
}
