package com.songly.nowplaying;

import com.songly.nowplaying.dto.CompleteConnectRequest;
import com.songly.nowplaying.dto.ConnectResponse;
import com.songly.nowplaying.dto.FriendNowPlayingResponse;
import com.songly.nowplaying.dto.ManualNowPlayingRequest;
import com.songly.nowplaying.dto.NowPlayingSettingsResponse;
import com.songly.nowplaying.dto.NowPlayingStatusResponse;
import com.songly.nowplaying.dto.UpdateNowPlayingSettingsRequest;
import com.songly.common.web.ApiError;
import com.songly.common.web.ApiException;
import com.songly.common.web.WebAppProperties;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/now-playing")
class NowPlayingController {

	private static final String MUSIC_PROVIDER_ERROR = "MUSIC_PROVIDER_ERROR";
	private static final String WEB_RESULT_PATH = "/now-playing/spotify";

	private final NowPlayingService nowPlayingService;
	private final NowPlayingStreamHub streamHub;
	private final NowPlayingProperties properties;
	private final WebAppProperties webAppProperties;

	NowPlayingController(NowPlayingService nowPlayingService, NowPlayingStreamHub streamHub,
			NowPlayingProperties properties, WebAppProperties webAppProperties) {
		this.nowPlayingService = nowPlayingService;
		this.streamHub = streamHub;
		this.properties = properties;
		this.webAppProperties = webAppProperties;
	}

	@PostMapping("/spotify/connect")
	@SecurityRequirement(name = "bearerAuth")
	ConnectResponse connect(Authentication authentication,
			@Parameter(description = "Dokąd wrócić po autoryzacji: `app` — aplikacja mobilna, `web` — strona internetowa", schema = @Schema(allowableValues = {
					"app", "web"}, defaultValue = "app")) @RequestParam(defaultValue = "app") String client) {
		ConnectClient connectClient = "web".equals(client) ? ConnectClient.WEB : ConnectClient.APP;
		return new ConnectResponse(nowPlayingService.beginConnect(currentUserId(authentication), connectClient));
	}

	@GetMapping("/spotify/callback")
	@ApiResponse(responseCode = "302", description = "Przekierowanie do aplikacji albo na stronę (zależnie od `client` z `POST /spotify/connect`) z wynikiem w parametrze `result`: "
			+ "`authorized` z jednorazowym biletem w `ticket` (aplikacja kończy nim łączenie przez "
			+ "`POST /spotify/connect/complete`), `denied` (użytkownik odmówił zgody) albo `error` z kodem błędu "
			+ "w `code` (`INVALID_OAUTH_STATE`, `MUSIC_PROVIDER_ERROR`)", content = @Content)
	@ApiResponse(responseCode = "400", description = "Brak parametru `state` (`MISSING_PARAMETER`)", content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ApiError.class)))
	ResponseEntity<Void> callback(@RequestParam String state, @RequestParam(required = false) String code,
			@RequestParam(required = false) String error) {
		if (code == null) {
			nowPlayingService.abandonConnect(state);
			return "access_denied".equals(error)
					? backToClient(state, "denied", null, null)
					: backToClient(state, "error", "code", MUSIC_PROVIDER_ERROR);
		}
		String ticket;
		try {
			ticket = nowPlayingService.acceptAuthorization(state, code);
		} catch (ApiException e) {
			return backToClient(state, "error", "code", e.getCode());
		}
		return backToClient(state, "authorized", "ticket", ticket);
	}

	private ResponseEntity<Void> backToClient(String state, String result, String paramName, String paramValue) {
		String resultUrl = switch (ConnectClient.ofState(state)) {
			case APP -> properties.getConnectResultUrl();
			case WEB -> webAppProperties.getAppUrl() + WEB_RESULT_PATH;
		};
		UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(resultUrl).queryParam("result", result);
		Optional.ofNullable(paramValue).ifPresent(value -> builder.queryParam(paramName, value));
		URI location = builder.build().toUri();
		return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
	}

	@PostMapping("/spotify/connect/complete")
	@SecurityRequirement(name = "bearerAuth")
	@ApiResponse(responseCode = "204", description = "Spotify połączony", content = @Content)
	@ApiResponse(responseCode = "400", description = "Bilet nieznany, zużyty, wygasły albo z łączenia rozpoczętego na innym "
			+ "koncie (`INVALID_CONNECT_TICKET`), kod Spotify wygasł (`INVALID_AUTHORIZATION_CODE`) albo puste pole "
			+ "(`VALIDATION_ERROR`)", content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "502", description = "Spotify nie odpowiedział poprawnie (`MUSIC_PROVIDER_ERROR`)", content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ApiError.class)))
	ResponseEntity<Void> completeConnect(Authentication authentication,
			@Valid @RequestBody CompleteConnectRequest request) {
		nowPlayingService.completeConnect(currentUserId(authentication), request.ticket());
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/spotify")
	@SecurityRequirement(name = "bearerAuth")
	ResponseEntity<Void> disconnect(Authentication authentication) {
		nowPlayingService.disconnect(currentUserId(authentication));
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/me")
	@SecurityRequirement(name = "bearerAuth")
	@ApiResponse(responseCode = "200", description = "Aktualny status", content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = NowPlayingStatusResponse.class)))
	@ApiResponse(responseCode = "204", description = "Nic aktualnie nie gra — także gdy nie ma podłączonego "
			+ "serwisu muzycznego ani ręcznego statusu (stan każdego nowego konta)", content = @Content)
	@ApiResponse(responseCode = "409", description = "Utracono dostęp do serwisu muzycznego — połączenie zostało "
			+ "usunięte, trzeba przejść OAuth ponownie (`PROVIDER_REAUTHORIZATION_REQUIRED`)", content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "502", description = "Serwis muzyczny nie odpowiedział poprawnie (`MUSIC_PROVIDER_ERROR`)", content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ApiError.class)))
	ResponseEntity<NowPlayingStatusResponse> myStatus(Authentication authentication) {
		return nowPlayingService.getStatus(currentUserId(authentication)).map(ResponseEntity::ok)
				.orElseGet(() -> ResponseEntity.noContent().build());
	}

	@GetMapping("/friends")
	@SecurityRequirement(name = "bearerAuth")
	List<FriendNowPlayingResponse> friendsNowPlaying(Authentication authentication) {
		return nowPlayingService.friendsNowPlaying(currentUserId(authentication));
	}

	@GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
	@SecurityRequirement(name = "bearerAuth")
	@ApiResponse(responseCode = "200", description = "Strumień zdarzeń `now-playing`. "
			+ "Każde zdarzenie niesie jeden obiekt; `status: null` znaczy, że znajomy przestał słuchać.", content = @Content(mediaType = MediaType.TEXT_EVENT_STREAM_VALUE, schema = @Schema(implementation = FriendNowPlayingResponse.class)))
	@ApiResponse(responseCode = "429", description = "Przekroczony limit równoległych strumieni na użytkownika", content = @Content(mediaType = MediaType.APPLICATION_JSON_VALUE, schema = @Schema(implementation = ApiError.class)))
	SseEmitter stream(Authentication authentication) {
		return streamHub.subscribe(currentUserId(authentication));
	}

	@GetMapping("/settings")
	@SecurityRequirement(name = "bearerAuth")
	NowPlayingSettingsResponse settings(Authentication authentication) {
		return nowPlayingService.getSettings(currentUserId(authentication));
	}

	@PutMapping("/settings")
	@SecurityRequirement(name = "bearerAuth")
	ResponseEntity<Void> updateSettings(Authentication authentication,
			@Valid @RequestBody UpdateNowPlayingSettingsRequest request) {
		nowPlayingService.updateSettings(currentUserId(authentication), request);
		return ResponseEntity.noContent().build();
	}

	@PutMapping("/manual")
	@SecurityRequirement(name = "bearerAuth")
	ResponseEntity<Void> setManualStatus(Authentication authentication,
			@Valid @RequestBody ManualNowPlayingRequest request) {
		nowPlayingService.setManualStatus(currentUserId(authentication), request);
		return ResponseEntity.noContent().build();
	}

	@DeleteMapping("/manual")
	@SecurityRequirement(name = "bearerAuth")
	ResponseEntity<Void> clearManualStatus(Authentication authentication) {
		nowPlayingService.clearManualStatus(currentUserId(authentication));
		return ResponseEntity.noContent().build();
	}

	private UUID currentUserId(Authentication authentication) {
		return (UUID) authentication.getPrincipal();
	}
}
