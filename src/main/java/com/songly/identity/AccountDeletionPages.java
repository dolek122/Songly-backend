package com.songly.identity;

import com.songly.common.web.HtmlPage;
import com.songly.legal.LegalDocuments;
import org.springframework.web.util.HtmlUtils;

final class AccountDeletionPages {

	static final String START_PATH = "/account-deletion";
	static final String CONFIRM_PATH = "/account-deletion/confirm";

	private AccountDeletionPages() {
	}

	static String start(long ttlMinutes, String error) {
		String errorBlock = error == null
				? ""
				: "<p class=\"error\" role=\"alert\">" + HtmlUtils.htmlEscape(error) + "</p>";
		return HtmlPage.layout("Usuwanie konta Songly", """
				<h1>Usuwanie konta Songly</h1>
				<p>Na tej stronie usuniesz swoje konto w aplikacji Songly razem ze wszystkimi
				danymi — także wtedy, gdy nie masz już aplikacji na telefonie.</p>

				<h2>W aplikacji</h2>
				<p>Zaloguj się i w zakładce <b>Profil</b> wybierz usunięcie konta. Aplikacja
				poprosi o hasło.</p>

				<h2>Bez aplikacji</h2>
				<ol>
				  <li>Wpisz adres e-mail, na który założono konto.</li>
				  <li>Otwórz link z wiadomości, którą od nas dostaniesz. Jest ważny przez %d min.</li>
				  <li>Na stronie z linku potwierdź usunięcie przyciskiem.</li>
				</ol>
				%s
				<form method="post" action="%s">
				  <label for="email">Adres e-mail konta</label>
				  <input id="email" name="email" type="email" autocomplete="email" required>
				  <button type="submit">Wyślij link</button>
				</form>
				<p class="note">Ze względów bezpieczeństwa nie mówimy tutaj, czy pod danym adresem
				jest konto. Wiadomość przyjdzie tylko wtedy, gdy jest.</p>

				<h2>Co usuwamy</h2>
				<p>Od razu i na stałe — bez okresu karencji i bez możliwości przywrócenia:</p>
				<ul>
				  <li>konto i dane logowania,</li>
				  <li>profil, zdjęcie profilowe i ulubione gatunki,</li>
				  <li>posty ze zdjęciami (razem z komentarzami innych osób pod nimi), zdjęcia wgrane,
				  ale nieopublikowane, komentarze, polubienia i udostępnienia,</li>
				  <li>znajomych, zaproszenia i blokady,</li>
				  <li>członkostwa w społecznościach; społeczności, których jesteś właścicielem,
				  usuwamy w całości, razem z postami innych osób,</li>
				  <li>powiadomienia, ustawienia powiadomień i telefony zarejestrowane do powiadomień
				  push,</li>
				  <li>połączenie ze Spotify i status „teraz gram”,</li>
				  <li>złożone przez Ciebie zgłoszenia i historię decyzji moderacyjnych wobec Ciebie.</li>
				</ul>

				<h2>Co zostaje</h2>
				<ul>
				  <li>Anonimowe liczniki statystyczne (np. ile kont założono danego dnia). Nie
				  zawierają niczego, co wskazuje na Ciebie.</li>
				  <li>Decyzje, które podjąłeś jako moderator społeczności (np. bany), zostają w
				  społeczności, ale bez wskazania Ciebie jako ich autora.</li>
				  <li>Logi techniczne serwera mogą przez krótki czas zawierać identyfikator konta
				  (nigdy adres e-mail). Usuwają się same po upływie okresu przechowywania logów.</li>
				</ul>
				<p>Więcej w <a href="%s">polityce prywatności</a>.</p>
				""".formatted(ttlMinutes, errorBlock, START_PATH, LegalDocuments.PRIVACY_PATH));
	}

	static String linkSent(long ttlMinutes) {
		return HtmlPage.layout("Sprawdź skrzynkę — Songly", """
				<h1>Sprawdź skrzynkę</h1>
				<p>Jeśli pod podanym adresem jest konto Songly, wysłaliśmy na niego link do
				potwierdzenia usunięcia. Link jest ważny przez %d min.</p>
				<p>Nic nie przyszło? Zajrzyj do folderu ze spamem albo spróbuj ponownie za minutę.</p>
				<p><a href="%s">Wróć</a></p>
				""".formatted(ttlMinutes, START_PATH));
	}

	static String confirm(String token) {
		return HtmlPage.layout("Potwierdź usunięcie konta — Songly", """
				<h1>Potwierdź usunięcie konta</h1>
				<p>Usunięcie jest <b>nieodwracalne</b>. Znikną profil, zdjęcia, posty, komentarze,
				znajomości i społeczności, których jesteś właścicielem.</p>
				<form method="post" action="%s">
				  <input type="hidden" name="token" value="%s">
				  <button type="submit" class="danger">Usuń konto na stałe</button>
				</form>
				<p class="note">Jeśli nie chcesz usuwać konta, po prostu zamknij tę stronę.</p>
				""".formatted(CONFIRM_PATH, HtmlUtils.htmlEscape(token)));
	}

	static String deleted() {
		return HtmlPage.layout("Konto usunięte — Songly", """
				<h1>Konto usunięte</h1>
				<p>Twoje konto Songly i wszystkie dane opisane na stronie usuwania konta zostały
				usunięte.</p>
				<p>Jeśli aplikacja jest jeszcze na Twoim telefonie, wyloguje Cię przy najbliższym
				połączeniu z serwerem.</p>
				""");
	}

	static String invalidLink(long ttlMinutes) {
		return HtmlPage.layout("Link nieważny — Songly", """
				<h1>Ten link jest nieważny</h1>
				<p>Mógł wygasnąć (jest ważny przez %d min), zostać już użyty albo zastąpiony
				nowszym linkiem.</p>
				<p><a href="%s">Zamów nowy link</a></p>
				""".formatted(ttlMinutes, START_PATH));
	}
}
