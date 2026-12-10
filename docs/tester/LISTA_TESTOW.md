# Syzygy 0.9.0 - lista testów

Dziękuję za pomoc w testach. Syzygy śledzi powtarzalne cykle (np. treningowe, snu, projektowe), ich fazy i to,
kiedy fazy różnych cykli nakładają się na siebie. Aplikacja działa w całości na telefonie: nie ma konta, nie
łączy się z internetem i nic nie wysyła.

Każdy punkt ma postać: **co zrobić** -> *co powinno się stać*. Zaznacz `[x]`, gdy działa. Gdy nie działa,
zapisz numer punktu i opisz problem (wzór zgłoszenia na końcu).

Potrzebne: telefon z Androidem 8 lub nowszym, ok. 1-2 godziny (część testów czeka na powiadomienia).

## 0. Instalacja

- [ ] 0.1 Skopiuj plik `Syzygy-0.9.0.apk` na telefon i otwórz go. -> *Android zapyta o zgodę na instalację
  z tego źródła (np. z menedżera plików albo przeglądarki). Zezwól. Jeśli pojawi się ostrzeżenie Play Protect
  o nieznanej aplikacji, wybierz „Więcej szczegółów” -> „Zainstaluj mimo to”.*
- [ ] 0.2 Otwórz aplikację. -> *Ekran „Syzygy” z pustą listą cykli. Na starcie aplikacja **nie** prosi
  o żadne uprawnienia.*
- [ ] 0.3 Całość po polsku, także gdy telefon ma inny język.

## 1. Fazy

- [ ] 1.1 Dolny pasek: **Fazy** -> karta **Fazy** -> **+**. Nazwa „Regeneracja”, kolor, ikona, zapisz. ->
  *Faza jest na liście.*
- [ ] 1.2 Spróbuj dodać drugą fazę o tej samej nazwie (także „regeneracja” małymi literami). -> *Komunikat
  o zajętej nazwie, zapis zablokowany.*
- [ ] 1.3 Edytuj fazę, włącz „Powiadamiaj o wejściu cyklu w tę fazę”. -> *Pierwszy raz: systemowa prośba
  o zgodę na powiadomienia. Zezwól.*

## 2. Cykle

- [ ] 2.1 **Cykle** -> **+**. Nazwa „Trening”, stała długość 7 dni, start dziś 8:00. Dwa odcinki: 2 dni
  „Regeneracja”, potem odcinek z zaznaczonym „Wypełnia resztę” w nowej fazie dodanej z formularza. ->
  *Podgląd osi pokazuje oba odcinki w kolorach faz. Zapis działa, cykl jest na liście.*
- [ ] 2.2 Nowy cykl **Kalendarzowy**, jednostka **Miesiąc**: odcinek 5 dni + ostatni „Wypełnia resztę”. ->
  *Zapis działa. W szczegółach cyklu ostatni odcinek kończy się z końcem miesiąca.*
- [ ] 2.3 Cykl kalendarzowy tygodniowy z odcinkiem dłuższym niż 7 dni. -> *Błąd walidacji, zapis zablokowany.*
- [ ] 2.4 Cykl stały ze startem w przyszłości. -> *Na liście „Startuje za …”.*
- [ ] 2.5 Odcinek „Cały dzień”: zaznacz pole przy odcinku. -> *Odcinek zaczyna się o północy, czasy w pełnych dniach.*

## 3. Ekran główny i szczegóły

- [ ] 3.1 Lista: przy każdym cyklu bieżąca faza i „zmiana za …”, pod spodem mini oś z pionową linią „teraz”.
- [ ] 3.2 Przełącz okno **Tydzień / Miesiąc / Rok**. -> *Wszystkie osie zmieniają zakres razem.*
- [ ] 3.3 Przeciągnij cykl za uchwyt w inne miejsce. -> *Kolejność zostaje po ponownym otwarciu aplikacji.*
- [ ] 3.4 Dotknij cyklu. -> *Szczegóły: bieżąca faza i czas do jej końca, oś okresu, lista odcinków,
  5 najbliższych zmian.*
- [ ] 3.5 W szczegółach menu (trzy kropki): **Wycisz powiadomienia**, potem **Archiwizuj**. -> *Ikona
  wyciszenia przy cyklu; cykl w archiwum znika z listy, da się go przywrócić.*

## 4. Dane testowe (szybkie cykle)

Plik `syzygy-dane-testowe.json` ma dwa cykle po 20 minut: „Szybki A” i „Szybki B”. W każdych 20 minutach
oba są naraz w fazie „Szczyt” przez 4 minuty i w fazie „Wzrost” przez 8 minut. Dzięki temu nakładania,
kombinacje i powiadomienia widać od razu.

- [ ] 4.1 Skopiuj plik na telefon (np. do Pobranych). **Ustawienia** (zębatka u góry) -> **Importuj** ->
  wybierz plik -> **Dołącz** -> **Importuj**. -> *„Zaimportowano: 2 cykle, 2 nowe fazy, 1 kombinacja.”*
- [ ] 4.2 Zaimportuj ten sam plik drugi raz. -> *Nic się nie dubluje (cykle pominięte).*
- [ ] 4.3 Gdy oba cykle są w „Szczycie”, pasek **Teraz** na górze listy pokazuje „Szczyt · 2 cykle”
  (a gdy oba są we „Wzroście” - „Wzrost · 2 cykle”). Dotknięcie otwiera wyszukiwanie tej fazy.

## 5. Wyszukiwanie

- [ ] 5.1 Lupa u góry -> wybierz fazę -> **Teraz**. -> *Cykle, które są teraz w tej fazie, z przedziałami
  czasu i następnym wejściem.*
- [ ] 5.2 **Dzień** -> wybierz jutro. Potem **Zakres** -> kilka dni. -> *Przedziały zgodne z osią cyklu.*

## 6. Kombinacje

- [ ] 6.1 **Fazy** -> karta **Kombinacje**. -> *„A i B w szczycie” z warunkami i statusem („Aktywna teraz”
  albo „Następne okno … za …”).*
- [ ] 6.2 Dotknij kombinacji. -> *Lista okien (część wspólna obu faz, po 4 minuty) i następne okno.*
- [ ] 6.3 **+** na karcie Kombinacje: dwa warunki „cykl + faza”. Spróbuj wybrać ten sam cykl dwa razy albo
  zapisać z jednym warunkiem. -> *Komunikat o błędzie.*
- [ ] 6.4 Edytuj „A i B w szczycie”, włącz powiadomienia z wyprzedzeniem 1 min, zapisz. -> *Minutę przed
  oknem powiadomienie „Szybki A i Szybki B: kombinacja od dziś HH:MM do HH:MM”, w momencie okna drugie.
  Dotknięcie otwiera okna kombinacji z tym momentem.* Potem wyłącz te powiadomienia, żeby nie przychodziły co 20 minut.

## 7. Powiadomienia

- [ ] 7.1 W fazie „Wzrost” włącz powiadomienie o wejściu. -> *Gdy pojawi się okno o „dokładnych alarmach”,
  przejdź do ustawień i zezwól.* Przy najbliższym wejściu cyklu w „Wzrost”: *powiadomienie „Cykl Szybki A
  wchodzi teraz w fazę Wzrost” co do minuty.*
- [ ] 7.2 Dotknięcie powiadomienia o wejściu. -> *Otwierają się szczegóły tego cyklu.*
- [ ] 7.3 W fazie „Szczyt” włącz powiadomienie o nakładaniu (próg 2, wyprzedzenie 1 min). -> *Minutę przed
  nakładaniem i w momencie: „Szczyt: 2 cykle naraz …”. Dotknięcie otwiera wyszukiwanie z tą fazą.*
- [ ] 7.4 Wycisz „Szybki A” (menu w szczegółach). -> *Przestają przychodzić jego powiadomienia
  i powiadomienia o nakładaniu/kombinacji z jego udziałem.* Odcisz po teście.
- [ ] 7.5 Uruchom telefon ponownie (przy włączonych powiadomieniach). -> *Po restarcie powiadomienia dalej
  przychodzą bez otwierania aplikacji.*
- [ ] 7.6 Po testach wyłącz powiadomienia w fazach „Szczyt” i „Wzrost” (inaczej przychodzą co kilka minut).

## 8. Podsumowanie dnia

- [ ] 8.1 **Ustawienia** -> **Dzienne podsumowanie** -> włącz, ustaw godzinę za 2-3 minuty. -> *O tej godzinie
  powiadomienie „Dziś: N zdarzeń” z listą (godzina · co się stanie), albo „Dziś bez zdarzeń”.*
- [ ] 8.2 Dotknięcie podsumowania. -> *Otwiera ekran główny.*
- [ ] 8.3 Wyłącz podsumowanie. -> *Następnego dnia nie przychodzi.*

## 9. Kalendarz

- [ ] 9.1 **Ustawienia** -> **Eksport do kalendarza „Syzygy”** -> włącz. -> *Prośba o dostęp do kalendarza.
  Po zgodzie w aplikacji Kalendarz pojawia się kalendarz „Syzygy” z wydarzeniami „Faza · Cykl”.*
- [ ] 9.2 Zmień odcinek cyklu. -> *Wydarzenia w kalendarzu zmieniają się (może to potrwać chwilę).*
- [ ] 9.3 Wyłącz eksport i potwierdź. -> *Kalendarz „Syzygy” znika ze wszystkimi wydarzeniami.*
- [ ] 9.4 Dodaj w swoim kalendarzu wydarzenie (np. „Start testu” jutro 9:00). Nowy cykl stały -> **Start
  z kalendarza** -> wyszukaj „start”, wybierz. -> *Start cyklu: jutro 9:00. Wydarzenie całodniowe ustawia
  północ.*

## 10. Kopia danych (JSON)

- [ ] 10.1 **Ustawienia** -> **Eksportuj** -> zapisz plik. Potem **Importuj** ten plik -> **Zastąp wszystko**.
  -> *Wszystkie fazy, cykle i kombinacje wyglądają tak samo jak przed importem.*
- [ ] 10.2 W szczegółach cyklu menu -> **Eksportuj do JSON**. -> *Plik z jednym cyklem i jego fazami.*
- [ ] 10.3 Spróbuj zaimportować dowolny inny plik (np. .txt). -> *„Ten plik nie jest kopią Syzygy
  albo jest uszkodzony.” Dane bez zmian.*

## 11. Widżet

- [ ] 11.1 Przytrzymaj puste miejsce na ekranie głównym telefonu -> Widżety -> **Syzygy** -> dodaj. ->
  *„Teraz” (nakładania i aktywne kombinacje) oraz bieżące fazy pierwszych cykli z godziną zmiany.*
- [ ] 11.2 Poczekaj na zmianę fazy szybkiego cyklu (bez otwierania aplikacji). -> *Widżet pokazuje nową fazę
  najpóźniej kilka minut po zmianie.*
- [ ] 11.3 Zmień rozmiar widżetu. -> *Mieści się tyle cykli, ile pozwala wysokość, reszta jako „i jeszcze N”.*
- [ ] 11.4 Dotknij widżetu. -> *Otwiera aplikację.*

## 12. Ogólne

- [ ] 12.1 Obróć telefon i przełącz tryb ciemny. -> *Nic nie znika ani nie nachodzi na siebie.*
- [ ] 12.2 Włącz tryb samolotowy. -> *Wszystko działa tak samo.*
- [ ] 12.3 Zmień w ustawieniach telefonu strefę czasową i wróć do poprzedniej. -> *Fazy i powiadomienia
  trzymają się czasu lokalnego (faza o 8:00 dalej jest o 8:00).*
- [ ] 12.4 Nic nie zamyka się samo (brak komunikatu „Aplikacja Syzygy została zatrzymana”).

## Zgłoszenie problemu

```text
Punkt: (np. 7.3)
Telefon i Android: (np. Samsung A54, Android 14)
Co zrobiłem/zrobiłam:
Co się stało:
Czego się spodziewałem/spodziewałam:
Godzina zdarzenia: (ważne przy powiadomieniach)
Zrzut ekranu: (jeśli się da)
```
