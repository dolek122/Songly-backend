# Songly — backend

REST API (`/api/v1`) aplikacji Songly: posty i znajomi, „teraz gram” (Spotify albo status ręczny), dopasowania po gatunkach i społeczności. Klient: [Songly-mobile](https://github.com/dolek122/Songly-mobile).

Java 21, Spring Boot 4, PostgreSQL 16 (Flyway), Redis 7, magazyn S3 (lokalnie MinIO).

## Uruchomienie

Wymagania: JDK 21 i Docker.

```
docker compose up -d
./mvnw spring-boot:run
```

API: http://localhost:8080, Swagger UI: http://localhost:8080/swagger-ui.html

### Spotify lokalnie

1. W [Spotify Developer Dashboard](https://developer.spotify.com/dashboard) dodaj Redirect URI `http://127.0.0.1:8080/api/v1/now-playing/spotify/callback` (Spotify nie przyjmuje `localhost`), a w User Management e-mail konta Spotify do testów.
2. Przed uruchomieniem backendu ustaw `SPOTIFY_CLIENT_ID` i `SPOTIFY_CLIENT_SECRET`.
3. Na emulatorze Androida przekieruj port, inaczej powrót ze Spotify trafi do samego emulatora:

   ```
   adb reverse tcp:8080 tcp:8080
   ```

   Po każdym restarcie emulatora trzeba to powtórzyć.

## Testy

```
./mvnw verify
```

Testy integracyjne wymagają działającego Dockera. Formatowanie poprawia `./mvnw spotless:apply`.

## Kontrakt API

`docs/api/openapi.json` jest generowany z kodu i sprawdzany w CI. Po zmianie API:

```
./mvnw test -Dtest=OpenApiSpecExportTest -Dopenapi.export=true
```

## Konfiguracja i wdrożenie

Zmienne środowiskowe: `.env.example`. Lokalnie nic nie trzeba ustawiać.

Wdrożenie na Render według `render.yaml`. Sekrety (`sync: false`) ustawia się w panelu Rendera.
