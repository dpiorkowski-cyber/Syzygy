# Syzygy - specyfikacja

Stan na: 2026-12-10

## Wizja i zakres

Syzygy to natywna aplikacja na Androida, która śledzi powtarzalne cykle, ich fazy i momenty, w których różne cykle są w tej samej fazie. Pierwsze wydanie obejmuje pełny zakres decyzji 1-7, bez etapowania (decyzja 8a).

Główne funkcje:

- Dodawanie cykli o stałej długości albo kalendarzowych (tydzień, miesiąc, rok), podzielonych na odcinki z fazami o różnym czasie trwania
- Wspólny katalog faz, z którego korzystają wszystkie cykle
- Ekran główny z listą cykli, paskiem „Teraz” i wspólną osią czasu
- Powiadomienia o wejściu cyklu w fazę i o nakładaniu się cykli w tej samej fazie, z wyprzedzeniem
- Wyszukiwanie cykli w danej fazie teraz, w wybranym dniu albo zakresie dat
- Eksport faz do osobnego kalendarza w telefonie oraz eksport i import danych w JSON
- Kombinacje faz: „cykl A w fazie X i cykl B w fazie Y” z wyszukiwaniem okien czasowych i powiadomieniami
- Dzienne podsumowanie powiadomień o wybranej godzinie
- Import startu cyklu z wydarzenia w kalendarzu telefonu
- Widżet na ekran główny z paskiem „Teraz”

Aplikacja działa w całości lokalnie i nie ma uprawnienia INTERNET.

## Podjęte decyzje

Wszystkie decyzje projektowe są zamknięte. Rozszerzenia odłożone przy decyzjach 1C, 4aC i 6C trafiają razem do jednego pakietu „reguły i kombinacje faz” (decyzja 9). Decyzje 9-12 dodane 2026-12-10, przed pierwszym testem u testera.

| Nr | Obszar | Wybór |
| --- | --- | --- |
| 1 | Co znaczy „ta sama faza” | Wspólny katalog faz |
| 2a | Zakotwiczenie w czasie | Hybryda: cykl o stałej długości albo kalendarzowy |
| 2b | Kalendarz | Eksport do osobnego kalendarza „Syzygy” |
| 3 | Stack | Kotlin + Jetpack Compose |
| 4a | Wyzwalacze powiadomień | Flaga na fazie w katalogu + powiadomienia o wejściu pojedynczego cyklu w fazę |
| 4b | Czas powiadomień | Z wyprzedzeniem i w momencie |
| 5a | Ekran główny | Lista cykli + pasek „Teraz” z aktywnymi nakładaniami |
| 5b | Mini oś czasu | Wspólne okno dla wszystkich wierszy + pełny cykl w szczegółach |
| 6 | Wyszukiwanie | Faza + czas (teraz, dzień, zakres) z następnym wejściem |
| 7 | Dane i backup | Auto Backup + eksport/import JSON, bez uprawnienia INTERNET |
| 8a | Zakres | Wszystko w jednym wydaniu |
| 8b | Dokładność czasu | Dni i godziny, czas w minutach, z opcją „cały dzień” |
| 9 | Reguły i kombinacje faz (1C, 4aC, 6C) | Wspólne zapisane kombinacje: 2 lub więcej warunków „cykl + faza”, używane do wyszukiwania okien i do powiadomień |
| 10 | Dzienne podsumowanie (4bC) | Dodatkowe, włączane w Ustawieniach z wyborem godziny; zwykłe powiadomienia działają dalej |
| 11 | Widżet | Klasyczny widżet Androida (RemoteViews), bez nowych bibliotek |
| 12 | Import startu z kalendarza (2bB) | Wybór wydarzenia z kalendarza telefonu ustawia start cyklu o stałej długości |

## Model danych

Fazy wiszą na odcinkach, a nie bezpośrednio na cyklu, więc jeden cykl może mieć tę samą fazę kilka razy (np. Szczyt, Spadek, Szczyt). „Ta sama faza” w dwóch cyklach oznacza ten sam identyfikator fazy z katalogu.

| Encja | Pola | Uwagi |
| --- | --- | --- |
| Faza | id, nazwa, kolor, ikona, powiadomOWejściu, powiadomONakładaniu, prógNakładania, wyprzedzenieMin | Próg = minimalna liczba cykli naraz w tej fazie, domyślnie 2. Wyprzedzenie 0 = tylko w momencie |
| Cykl | id, nazwa, typCzasu, jednostkaKalendarzowa, długośćMin, start, powiadomieniaWłączone, kolejność, zarchiwizowany | typCzasu: STAŁY albo KALENDARZOWY. Dla STAŁEGO liczą się długośćMin i start, dla KALENDARZOWEGO jednostka: TYDZIEŃ, MIESIĄC, ROK |
| Odcinek | id, cyklId, fazaId, kolejność, czasTrwaniaMin, całyDzień, wypełniaResztę | Dokładnie jeden odcinek w cyklu może mieć wypełniaResztę, zawsze ostatni w cyklu kalendarzowym |
| WpisKalendarza | odcinekId, początekWystąpienia, eventId | Mapowanie na wydarzenia w kalendarzu telefonu, potrzebne do aktualizacji i usuwania |
| Kombinacja | id, nazwa, powiadom, wyprzedzenieMin | Okno kombinacji trwa, gdy wszystkie jej warunki są spełnione jednocześnie |
| WarunekKombinacji | kombinacjaId, kolejność, cyklId, fazaId | Każdy warunek dotyczy innego cyklu. Kombinacja potrzebuje co najmniej 2 warunków |
| Ustawienia | oknoOsiCzasu, horyzontKalendarzaTygodnie, idKalendarza, podsumowanieWłączone, godzinaPodsumowania | Pojedynczy wiersz albo DataStore |

Usunięcie fazy używanej w odcinkach jest zablokowane, dopóki użytkownik nie wskaże fazy zastępczej (warunki kombinacji też przechodzą na fazę zastępczą). Wyłączenie powiadomień w cyklu wycisza go dla wejść, nakładań i kombinacji, w których występuje.

Usunięcie cyklu usuwa jego warunki z kombinacji. Kombinacja, której zostało mniej niż 2 warunki albo która ma cykl w archiwum, jest oznaczona jako nieaktywna: nie ma okien ani powiadomień, dopóki użytkownik jej nie poprawi.

## Model czasu

Cały silnik czasu opiera się na jednej funkcji: `wystąpienia(cykl, od, do)` (w kodzie `occurrences`), która zwraca listę wystąpień odcinków (odcinek, początek, koniec) w zadanym przedziale. Z niej korzystają oś czasu, pasek „Teraz”, wyszukiwanie, powiadomienia i eksport do kalendarza.

**Zasady ogólne**

- Czas pochodzi z zegara telefonu, w jego bieżącej strefie czasowej.
- Obliczenia idą na czasie lokalnym (LocalDateTime), więc faza zaczynająca się o 8:00 zostaje o 8:00 po zmianie czasu letniego i po podróży.
- Czasy trwania są przechowywane w minutach. Odcinek z flagą „cały dzień” ma granice o północy i długość w pełnych dniach.

**Cykl o stałej długości**

- Pozycja w cyklu = (teraz - start) modulo długość; odcinki są układane kolejno od początku cyklu.
- Przed datą startu cykl jest nieaktywny i pokazuje odliczanie do startu.
- Suma odcinków musi być równa długości cyklu, chyba że jeden odcinek wypełnia resztę.

**Cykl kalendarzowy**

- Okres zaczyna się w poniedziałek o 0:00, 1. dnia miesiąca albo 1 stycznia.
- Ostatni odcinek wypełnia resztę okresu, co obsługuje miesiące 28-31 dni i lata przestępne.
- Odcinki przed ostatnim muszą się zmieścić w najkrótszym okresie: 7 dni, 28 dni albo 365 dni. Formularz blokuje zapis, jeśli się nie mieszczą.

**Nakładanie**

Nakładanie wykrywa przegląd osi czasu (sweep line): wystąpienia wszystkich cykli są sortowane po czasie, a dla każdej fazy liczona jest liczba cykli aktywnych jednocześnie. Nakładanie trwa, dopóki ta liczba jest równa progowi fazy albo wyższa.

**Kombinacje**

Dla każdego warunku liczone są przedziały, w których cykl jest w danej fazie (z funkcji `wystąpienia`, sąsiednie odcinki tej samej fazy scalone). Okna kombinacji to część wspólna przedziałów wszystkich warunków. Wyszukiwanie pokazuje okna w wybranym czasie (teraz, dzień, zakres) i następne okno.

## Powiadomienia

Aplikacja wysyła cztery rodzaje powiadomień. Wejście i nakładanie są sterowane flagami fazy w katalogu, kombinacje flagą kombinacji, a wszystkie są wyciszane per cykl. Podsumowanie włącza się w Ustawieniach.

| Rodzaj | Kiedy | Przykład treści | Kanał Androida |
| --- | --- | --- | --- |
| Wejście w fazę | Wyprzedzenie fazy przed startem odcinka oraz w momencie startu | „Cykl Trening wchodzi w fazę Regeneracja za 1 dzień” | Wejście w fazę |
| Nakładanie | Wyprzedzenie fazy przed osiągnięciem progu oraz w momencie | „Szczyt: 3 cykle naraz od jutra 8:00 (Trening, Projekt, Sen)” | Nakładanie faz |
| Kombinacja | Wyprzedzenie kombinacji przed początkiem okna oraz w momencie | „Sen i Trening: kombinacja od jutra 8:00 do 12:00” | Kombinacje |
| Podsumowanie dnia | Codziennie o wybranej godzinie | „Dziś: 3 zdarzenia” + lista zdarzeń z 24 godzin od tej godziny (wejścia, nakładania, kombinacje z włączonymi powiadomieniami) albo „Dziś bez zdarzeń” | Podsumowanie dnia |

**Planowanie**

1. Planer liczy zdarzenia powiadomień na 7 dni do przodu z funkcji `wystąpienia` i wykrywania nakładań.
2. Każde zdarzenie dostaje alarm w AlarmManager ze stałym identyfikatorem, więc ponowne planowanie nadpisuje stare alarmy zamiast je dublować.
3. Planer uruchamia się po każdej zmianie danych, po restarcie telefonu, po zmianie czasu lub strefy oraz codziennie przez WorkManager.

**Uprawnienia**

- POST_NOTIFICATIONS (Android 13+): prośba przy pierwszym włączeniu dowolnego powiadomienia.
- SCHEDULE_EXACT_ALARM (Android 14+): prośba dopiero przy pierwszym odcinku godzinowym. Odcinki „cały dzień” używają niedokładnych alarmów i nie potrzebują tej zgody.
- RECEIVE_BOOT_COMPLETED: do odtworzenia alarmów po restarcie.

Powiadomienie o nakładaniu pojawia się raz na epizod. Gdy dołącza kolejny cykl, to samo powiadomienie jest aktualizowane zamiast tworzenia nowego. Dotknięcie otwiera wyszukiwanie z tą fazą i tym momentem. Dotknięcie powiadomienia o kombinacji otwiera jej okna z tym momentem, a podsumowania - aplikację.

Podsumowanie dnia używa dokładnego alarmu, jeśli jest zgoda, a bez niej niedokładnego.

## Ekrany

Nawigacja ma dwie zakładki na dolnym pasku, Cykle i Fazy, oraz Ustawienia pod ikoną na górnym pasku.

| Ekran | Zawartość | Akcje |
| --- | --- | --- |
| Cykle (główny) | Pasek „Teraz” z aktywnymi nakładaniami (kolor fazy + liczba cykli). Lista cykli: nazwa, bieżąca faza, czas do następnej zmiany, mini oś czasu we wspólnym oknie z jedną pionową linią „teraz” przez całą listę | Przełącznik okna: tydzień, miesiąc, rok. Dotknięcie nakładania otwiera wyszukiwanie. Przycisk dodania cyklu. Zmiana kolejności przeciąganiem |
| Szczegóły cyklu | Pełna oś jednego okresu cyklu ze znacznikiem „teraz”, lista odcinków, najbliższe zmiany faz | Edycja, wyciszenie powiadomień, archiwizacja, eksport cyklu do JSON |
| Formularz cyklu | Nazwa, typ czasu, długość i start albo jednostka kalendarzowa, lista odcinków: faza, czas trwania w minutach, godzinach lub dniach, „cały dzień”, „wypełnia resztę”. Podgląd osi na żywo | Wybór fazy z katalogu albo „utwórz nową fazę” bez wychodzenia z formularza. Walidacja sumy odcinków. „Start z kalendarza”: lista wydarzeń z kalendarzy telefonu (90 dni wstecz i do przodu, z wyszukiwaniem), wybór ustawia start (wydarzenie całodniowe = północ) |
| Fazy | Dwie karty: Fazy i Kombinacje. Katalog faz z liczbą cykli, które są w danej fazie teraz. Lista kombinacji z warunkami i stanem: aktywna teraz do…, następne okno za…, nieaktywna | Dodanie i edycja fazy: kolor, ikona, flagi powiadomień, próg, wyprzedzenie. Dodanie i edycja kombinacji: nazwa, warunki cykl + faza (faza z odcinków tego cyklu), powiadomienie, wyprzedzenie, usunięcie |
| Wyniki wyszukiwania | Cykle w wybranej fazie z przedziałami czasu i następnym wejściem dla każdego cyklu | Wybór momentu: teraz (domyślnie), dzień, zakres dat |
| Okna kombinacji | Okna, w których wszystkie warunki kombinacji są spełnione, i następne okno | Wybór momentu: teraz (domyślnie), dzień, zakres dat. Edycja kombinacji |
| Ustawienia | Eksport do kalendarza i horyzont w tygodniach, domyślne okno osi, dzienne podsumowanie i jego godzina, stan uprawnień | Eksport i import JSON, prośby o brakujące uprawnienia |
| Widżet | Pasek „Teraz” (aktywne nakładania i kombinacje) oraz bieżąca faza i czas do zmiany dla pierwszych cykli z listy | Dotknięcie otwiera aplikację. Odświeżanie po zmianie danych, przy najbliższej zmianie fazy i co 30 minut |

## Kalendarz i dane

**Eksport do kalendarza**

- Aplikacja tworzy lokalny kalendarz „Syzygy” przez CalendarContract i wpisuje do niego wystąpienia odcinków na 8 tygodni do przodu (horyzont ustawialny).
- Odcinki „cały dzień” trafiają jako wydarzenia całodniowe, pozostałe jako wydarzenia z godzinami. Tytuł: „Regeneracja · Trening”.
- Mapowanie WpisKalendarza pozwala aktualizować i usuwać wydarzenia po zmianie cyklu. Wyłączenie eksportu usuwa cały kalendarz.
- Uprawnienia: READ_CALENDAR i WRITE_CALENDAR, proszone przy włączeniu eksportu.

**Kopie i przenoszenie danych**

- Android Auto Backup obejmuje bazę Room i ustawienia, ale wyklucza WpisKalendarza, bo identyfikatory wydarzeń nie przenoszą się między telefonami. Po odtworzeniu eksport buduje kalendarz od nowa.
- Eksport JSON zawiera wersję schematu, fazy, cykle, odcinki i kombinacje z identyfikatorami UUID. Pliki z wcześniejszej wersji schematu (bez kombinacji) dalej się importują. Plik jest zapisywany przez systemowy wybór pliku.
- Import ma dwa tryby: „zastąp wszystko” oraz „dołącz”. W trybie „dołącz” fazy są dopasowywane po UUID, a przy konflikcie nazw użytkownik wybiera: scal albo utwórz nową.
- Aplikacja nie deklaruje uprawnienia INTERNET.

**Otwarte pytanie:** lokalny kalendarz „Syzygy” jest widoczny w aplikacji kalendarza na tym telefonie, ale nie synchronizuje się z kontem Google ani innymi urządzeniami. Alternatywą jest zapis do wybranego kalendarza Google, który się synchronizuje, ale miesza wydarzenia z innymi. Do czasu decyzji implementujemy kalendarz lokalny.

## Stack i architektura

Aplikacja używa architektury MVVM: ekrany w Compose czytają stan z ViewModeli przez StateFlow, a ViewModele korzystają z repozytoriów i silnika czasu.

| Warstwa | Pakiet | Zawartość |
| --- | --- | --- |
| Silnik czasu | domain | Czysty Kotlin bez zależności od Androida: `wystąpienia`, wykrywanie nakładań, wyszukiwanie, walidacja odcinków |
| Dane | data | Encje i DAO Room, repozytoria, DataStore na ustawienia |
| Powiadomienia | notify | Planer, odbiorniki alarmów, restartu i zmiany czasu, kanały powiadomień |
| Kalendarz | calendar | Tworzenie kalendarza „Syzygy” i synchronizacja wydarzeń przez CalendarContract |
| Kopie | backup | Eksport i import JSON (kotlinx.serialization), reguły Auto Backup |
| Interfejs | ui | Ekrany Compose (Material 3), Navigation Compose, ViewModele |

**Biblioteki i platforma:** Jetpack Compose z Material 3, Navigation Compose, Room, DataStore, WorkManager, Hilt do wstrzykiwania zależności, kotlinx.serialization, java.time. Minimalny Android 8.0 (API 26), docelowo najnowsze API.

**Testy:** silnik czasu ma testy jednostkowe JUnit z przypadkami granicznymi: 28, 29, 30 i 31 dni w miesiącu, 29 lutego, zmiana czasu w marcu i październiku, cykl przed datą startu, odcinek wypełniający resztę, nakładanie trzech cykli z progiem 2 i 3. Repozytoria są testowane na bazie Room w pamięci.

## Kolejność budowy, kryteria i ryzyka

Wydanie jest jedno, ale prace idą w kolejności zależności, żeby błędy w silniku czasu wychodziły w testach, a nie w powiadomieniach.

1. Szkielet projektu, Hilt, nawigacja, baza Room z encjami
2. Silnik czasu z pełnym zestawem testów jednostkowych
3. Katalog faz i formularz cyklu z walidacją i podglądem osi
4. Ekran główny, pasek „Teraz”, wspólna oś czasu, szczegóły cyklu
5. Zakładka Fazy i wyszukiwanie z czasem
6. Planer powiadomień, uprawnienia, odbiorniki restartu i zmiany czasu
7. Eksport do kalendarza
8. Eksport i import JSON, reguły Auto Backup
9. Kombinacje faz: model, migracja bazy, okna, ekrany, powiadomienia, JSON
10. Dzienne podsumowanie
11. Import startu cyklu z kalendarza
12. Widżet
13. Wersja release podpisana kluczem właściciela, APK i lista testów dla testera

**Kryteria akceptacji**

- [ ] Cykl miesięczny z ostatnim odcinkiem „wypełnia resztę” kończy się poprawnie w lutym, w miesiącach 30- i 31-dniowych
- [ ] Dwa cykle w tej samej fazie z progiem 2 dają powiadomienie z wyprzedzeniem i w momencie
- [ ] Powiadomienia przetrwają restart telefonu i zmianę czasu letniego
- [ ] Wyszukiwanie fazy w wybranym dniu zwraca cykle z poprawnymi przedziałami
- [ ] Eksport JSON i import w trybie „zastąp wszystko” odtwarzają identyczne dane
- [ ] Wyłączenie eksportu do kalendarza usuwa wszystkie wydarzenia „Syzygy”
- [ ] Kombinacja dwóch cykli pokazuje okna jako część wspólną ich faz i daje powiadomienie z wyprzedzeniem i w momencie
- [ ] Podsumowanie dnia przychodzi o wybranej godzinie z listą zdarzeń na 24 godziny
- [ ] Start cyklu można ustawić z wydarzenia w kalendarzu telefonu
- [ ] Widżet pokazuje to samo co pasek „Teraz” i odświeża się po zmianie fazy
- [ ] Aktualizacja z wersji bez kombinacji zachowuje wszystkie dane (migracja bazy)

**Ryzyka**

| Ryzyko | Skutek | Zabezpieczenie |
| --- | --- | --- |
| Wydanie wszystkiego naraz | Długo bez działającej wersji, błędy wychodzą na końcu | Kolejność prac powyżej i testy silnika czasu przed UI |
| Oszczędzanie baterii u producentów (Xiaomi, Samsung, Huawei) | Opóźnione lub zgubione alarmy | Ekran w Ustawieniach z instrukcją wyłączenia optymalizacji baterii |
| Odmowa zgody na dokładne alarmy | Powiadomienia godzinowe przychodzą z opóźnieniem | Informacja w aplikacji i fallback na niedokładne alarmy |
| Dużo cykli i długi horyzont | Wolne liczenie nakładań | Liczenie w tle i cache wystąpień na bieżący horyzont |

## Odłożone na później

Brak. Wcześniej odłożone funkcje weszły do zakresu jako decyzje 9-12 i kroki 9-12.
