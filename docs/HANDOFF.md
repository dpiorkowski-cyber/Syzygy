# HANDOFF

branch: phase-13-release
step: 13 - release dla testera (zrobione; APK w dist/, PR do main)
updated: 2026-12-10

## Stan

- Kroki 1-8 są w `main` (PR #1 i #2). Kroki 9-13 (kombinacje, podsumowanie, start z kalendarza, widżet, wydanie
  release dla testera) dopisane do SPEC.md i CLAUDE.md za zgodą użytkownika (commit 423d27c). Gałęzie łańcuchem:
  `phase-9-combinations` -> `phase-10-summary` -> ... Na końcu jeden PR do `main`.
- Krok 9: 164 testy, `assembleDebug` i `lintDebug` przechodzą. Na emulatorze sprawdzone: migracja bazy 1 -> 2 na
  prawdziwych danych, tworzenie kombinacji w UI, lista ze statusem, ekran okien, import kombinacji z JSON,
  planowane alarmy kombinacji (`combination|...` w `scheduled_alarms.txt`).
- Krok 9, dalej: powiadomienie kombinacji przyszło punktualnie, dotknięcie otwiera ekran okien z momentem.
- Krok 10: 173 testy, build i lint przechodzą. Na emulatorze: sekcja w Ustawieniach, wybór godziny,
  podsumowanie przyszło o wybranej godzinie, następne od razu zaplanowane na jutro.
- Krok 11: 177 testów, build i lint przechodzą, sprawdzone na emulatorze (szczegóły niżej).
- Krok 12: 181 testów, build i lint przechodzą, widżet sprawdzony na emulatorze (szczegóły niżej).
- Krok 13: 182 testy, build i lint przechodzą. Na emulatorze jest teraz podpisana wersja release z danymi
  testera - przed instalacją debug trzeba ją odinstalować (inny podpis).
- Na emulatorze dodatkowo: cykle "Krotki A" / "Krotki B" (10 min) i kombinacje "Test kombinacji", "Sen i Trening".
- Krok 8: 139 testów, `assembleDebug` i `lintDebug` przechodzą. Na emulatorze sprawdzone: eksport całości,
  "dołącz" tego samego pliku (wszystko pominięte), konflikt nazw z wyborem "utwórz nową" (powstał "Szczyt (2)"),
  eksport cyklu ze szczegółów, "zastąp wszystko" -> ponowny eksport bajt w bajt identyczny (kryterium ze SPEC.md),
  plik z nowszej wersji -> komunikat. Auto Backup na lokalnym transporcie: `Success` (zawartości archiwum nie da się
  podejrzeć bez roota; reguły pilnuje `AutoBackupRulesTest`).
- Na emulatorze zostały pliki testowe w `Download/` i cykl "Sen kopia" usunięty przez "zastąp wszystko".
- Krok 6: 119 testów, `assembleDebug` i `lintDebug` przechodzą. Na emulatorze sprawdzone: prośba o powiadomienia
  przy pierwszym włączeniu flagi fazy, dialog o dokładnych alarmach po pierwszym odcinku godzinowym, powiadomienie
  o wejściu w fazę punktualnie (alarm dokładny), dotknięcie otwiera szczegóły cyklu, alarmy wracają po restarcie
  telefonu, wyciszenie cyklu anuluje alarmy, ekran Ustawień ze stanem uprawnień.
- NIE sprawdzone na emulatorze (tylko testy jednostkowe planera): powiadomienie o nakładaniu i jego dotknięcie
  (wyszukiwanie z momentem), zmiana strefy / czasu.
- Na emulatorze: cykl "Sen" ma fazę Szczyt, faza Regeneracja ma powiadomienie o wejściu, cykl "Test" (4 min) jest
  wyciszony.

## Następny krok

Wszystkie kroki 1-13 są zrobione. Paczka dla testera: `dist\Syzygy-0.9.0\` (APK podpisany kluczem właściciela,
lista testów, dane testowe), sprawdzona na emulatorze na czystej instalacji. Zostaje: przegląd i scalenie PR
z `phase-13-release` do `main`, poprawki po zgłoszeniach testera. Nową paczkę buduje
`.\scripts\build-tester-release.ps1` (przy każdym wydaniu podbić `versionCode`).

## Krok 13 - co jest gdzie (gałąź `phase-13-release`)

- `app/build.gradle.kts`: wersja 0.9.0 (versionCode 2). Podpis release z pliku
  `%USERPROFILE%\.syzygy\keystore.properties` (albo `-Psyzygy.signing=<plik>`); bez pliku release jest niepodpisany.
- `scripts/create-release-key.ps1`: jednorazowo tworzy klucz RSA 4096 (alias `syzygy`, ważny 10000 dni) i plik
  z hasłem (zapis odporny na znaki specjalne i polskie litery). Hasło nie przechodzi przez wiersz poleceń.
- `scripts/build-tester-release.ps1`: testy + `assembleRelease`, sprawdzenie podpisu (`apksigner`), paczka
  w `dist/` (w `.gitignore`).
- `docs/tester/LISTA_TESTOW.md` (lista dla testera, wg kryteriów ze SPEC.md) i `docs/tester/syzygy-dane-testowe.json`
  (dwa cykle po 20 min + kombinacja; `BackupCodecTest` pilnuje, że plik się wczytuje).
- Release z R8 sprawdzony na emulatorze (tymczasowym kluczem testowym): import JSON v2, lista, kombinacje,
  okna, wyszukiwanie, szczegóły, ustawienia, prośby o uprawnienia, alarmy - bez awarii.
- Migracji 1 -> 2 tester nie sprawdzi (nie ma starej wersji) - pokrywa ją `MigrationTest` i test na emulatorze
  z kroku 9.

## Krok 12 - co jest gdzie (gałąź `phase-12-widget`)

- `domain/widget/WidgetPlanner`: nakładania teraz (jak pasek "Teraz"), otwarte okna kombinacji, statusy cykli,
  `nextRefresh` = najbliższa zmiana fazy albo start któregoś cyklu (wtedy też zaczynają się i kończą nakładania
  i okna kombinacji).
- `widget/WidgetUpdater`: RemoteViews (`layout/widget_syzygy.xml`, `widget_row.xml`), czasy jako godziny
  ("do 14:05"), nie odliczanie - między odświeżeniami odliczanie by się zestarzało. Liczba cykli zależy od
  wysokości widżetu (RemoteViews nie mierzy, więc liczone w dp ze stałych w `WidgetUpdater`), reszta jako
  "i jeszcze N cykli". Odświeżenie przy zmianie fazy: niedokładny alarm `RTC` (bez budzenia telefonu).
- `widget/SyzygyWidgetProvider`: `onUpdate` (co 30 min, `updatePeriodMillis`), zmiana rozmiaru, `ACTION_REFRESH`.
  Zależności przez Hilt `@EntryPoint`. `RescheduleWorker` odświeża widżet po każdej zmianie danych, restarcie
  i zmianie czasu.
- Kolory widżetu w `values/colors.xml` i `values-night/colors.xml` (RemoteViews nie korzysta z motywu Compose).
- Na emulatorze: widżet dodany na ekran główny, pokazuje to samo co pasek "Teraz" + kombinacje, sam odświeżył
  się przy zmianie fazy i po aktualizacji aplikacji.

## Krok 11 - co jest gdzie (gałąź `phase-11-calendar-start`)

- `domain/calendar/PhoneEvents`: `localStart` (wydarzenie całodniowe = północ jego dnia, czytane w UTC jak
  w CalendarContract; inne w strefie telefonu), `search` (bez względu na wielkość liter, najbliższe "teraz"
  najpierw, ta sama nazwa o tej samej godzinie w dwóch kalendarzach - raz).
- `calendar/PhoneCalendarReader`: `CalendarContract.Instances` (rozwija wydarzenia powtarzające się),
  +-90 dni, bez kalendarza "Syzygy" (konto LOCAL).
- UI: przycisk "Start z kalendarza" pod startem cyklu stałego, `READ_CALENDAR` proszone przy pierwszym kliknięciu,
  po odmowie komunikat. `ui/cycleform/CalendarStartDialog` (wyszukiwanie + lista).
- Na emulatorze: kalendarz testowy "Domowy" (konto Test/LOCAL) z wydarzeniami "Pierwszy dzień cyklu",
  "Urlop" (całodniowe), "Trening". Sprawdzone: lista, wyszukiwanie, wybór całodniowego (00:00) i z godziną,
  odmowa zgody.

## Krok 10 - co jest gdzie (gałąź `phase-10-summary`)

- `domain/notify/DailySummaryPlanner`: `nextAt` (najbliższa godzina podsumowania ściśle po "teraz"), `next` -
  zdarzenia planera z 24 h od tej godziny, bez wyprzedzeń i aktualizacji nakładań. Działa na wyniku
  `NotificationPlanner.plan`, więc wyciszone cykle i fazy bez powiadomień same odpadają.
- `Settings.summaryEnabled` / `summaryTimeMinutes` (domyślnie 8:00) w DataStore.
- `NotificationScheduler`: jeden alarm `summary|<data>` poza limitem 200, zawsze "dokładny" (bez zgody spada na
  niedokładny w `AlarmScheduler`), `replanAfter = true` - po pokazaniu planuje następny dzień. Kanał
  "Podsumowanie dnia", dotknięcie -> `DeepLink.Home`. Treść: `NotificationTexts.summary` (max 7 zdarzeń +
  "i jeszcze N", bo rozwinięte powiadomienie mieści ok. 10 linii; zdarzenia następnego dnia z "jutro").
- UI: `ui/settings/SummarySection` (przełącznik + `TimePicker` w oknie). Włączenie podsumowania liczy się jako
  potrzeba powiadomień w `PermissionGate`, więc prośba o zgodę przychodzi sama (raz).

## Krok 9 - co jest gdzie (gałąź `phase-9-combinations`)

- `domain/model/Combination` + `CombinationCondition` (min. 2 warunki "cykl + faza").
- `domain/combination/CombinationEngine`: `problem` (za mało warunków, ten sam cykl 2 razy, brak cyklu, cykl
  w archiwum, faza spoza cyklu), `windows` = część wspólna scalonych przedziałów faz (`phaseIntervals`) z marginesem
  najdłuższego okresu, `windowAt`, `nextWindow` (szuka do 400 dni). Wyciszone cykle się liczą.
- Baza v2: tabele `combination` i `combination_condition` (klucze obce CASCADE do cyklu i fazy, więc usunięcie
  cyklu usuwa warunki). `data/db/Migrations.MIGRATION_1_2` - SQL skopiowany ze `schemas/.../2.json`;
  `MigrationTest` buduje bazę v1 z `1.json` i sprawdza dane po migracji. Usuwanie fazy z zastępstwem przepina też
  warunki (`CombinationDao.reassignPhase`).
- Powiadomienia: `NotificationKind.COMBINATION` (wyprzedzenie + moment), kanał "Kombinacje", pomijane gdy kombinacja
  ma problem albo któryś cykl jest wyciszony. Dotknięcie -> `DeepLink.Combination` (ekran okien z momentem).
  `DeepLink` przerobiony na jedną klasę z `putExtras` / `from`.
- JSON: `schemaVersion` 2 z listą `combinations`; pliki v1 dalej się wczytują. "Dołącz" pomija kombinacje, które
  już są (ten sam UUID).
- UI: zakładka Fazy ma karty Fazy / Kombinacje (`ui/combinations/CombinationsList`), ekran okien
  (`CombinationWindowsScreen`, ten sam wybór czasu co wyszukiwanie - wydzielony `ui/search/SearchTimeSelector`),
  formularz (`CombinationFormScreen` + `CombinationDraft`).

## Krok 8 - co jest gdzie (gałąź `phase-8-backup`)

- `backup/BackupCodec`: JSON (`schemaVersion` 1, fazy, cykle z odcinkami, UUID). Odrzuca: nie-JSON, brak pól,
  nieznane wartości, odcinki z nieistniejącą fazą, powtórzone id (`INVALID`) oraz plik z nowszej wersji
  (`NEWER_VERSION`). Nazwy pól są stałe - zmiana wymaga nowej wersji schematu.
- `backup/ImportPlanner`: "dołącz" - fazy po UUID; konflikt nazwy (inna faza, ta sama nazwa bez względu na wielkość
  liter) -> scal (odcinki dostają istniejącą fazę) albo nowa (nazwa "X (2)"); cykle, które już są (ten sam UUID),
  są pomijane, więc podwójny import nie dubluje; zajęte id odcinków dostają nowe UUID.
- `data/repository/BackupRepository`: eksport, "zastąp wszystko" (najpierw cykle, potem fazy - klucz obcy),
  "dołącz" (cykle na koniec listy), wszystko w transakcjach.
- `backup/BackupService`: odczyt/zapis plików z systemowego wyboru (bez uprawnień do pamięci), limit 10 MB,
  po imporcie `RescheduleWorker.runNow` (alarmy + kalendarz). Nazwa pliku z datą z `Clock`.
- UI: `ui/settings/BackupSection` (Eksportuj / Importuj, okna: tryb -> konflikty -> wynik / błąd), w szczegółach
  cyklu menu "Eksportuj do JSON" (plik z cyklem i tylko jego fazami) + snackbar.
- Auto Backup: `res/xml/backup_rules.xml` (Android 8-11) i `data_extraction_rules.xml` (12+) wykluczają
  `calendar.db` (z `-wal`, `-shm`, `-journal`); baza `syzygy.db` i DataStore są w kopii.
- `CalendarSync.calendarExists` sprawdza teraz także konto "Syzygy"/LOCAL: po odtworzeniu ustawień na innym
  telefonie zapisany numer kalendarza mógłby wskazywać cudzy kalendarz.

## Krok 7 - co jest gdzie (gałąź `phase-7-calendar`)

- `domain/calendar/CalendarPlanner`: wydarzenia od dziś na N tygodni (bez archiwum, z wyciszonymi), tytuł
  "Faza · Cykl", `diff` (dodaj / zmień / usuń; przeszłe wydarzenia istniejących odcinków zostają jako historia).
  Limit 1000 najbliższych wydarzeń na cykl - cykl 4-minutowy dawał ~40 tys. wydarzeń.
- `calendar/CalendarSync`: lokalny kalendarz (konto `LOCAL`, aplikacja jako "sync adapter"), `enable` / `disable`
  (usuwa cały kalendarz) / `sync`. Jeśli ktoś usunie kalendarz ręcznie, `sync` tworzy go od nowa.
  Uruchamiany przez `RescheduleWorker` razem z powiadomieniami (zmiany danych, restart, zmiana czasu, codziennie).
- Ustawienia: przełącznik eksportu (prośba o `READ_CALENDAR` / `WRITE_CALENDAR` przy włączeniu, potwierdzenie przy
  wyłączeniu), horyzont 1-52 tygodnie. Sprawdzone na emulatorze: tworzenie, liczba wydarzeń, usuwanie.
- Otwarte pytanie ze SPEC.md (kalendarz lokalny vs Google) bez zmian: zrobiony kalendarz lokalny.

## Krok 6 - co jest gdzie

- `domain/notify/NotificationPlanner`: czysta logika. Zdarzenia na 7 dni: wejście w fazę (wyprzedzenie + moment,
  kolejne odcinki tej samej fazy = jedno wejście), nakładanie (wyprzedzenie + moment + aktualizacja, gdy dołącza
  cykl; epizody, które zaczęły się ponad 31 dni temu, są pomijane). Stały `key` na alarm, `notificationKey` na
  powiadomienie (zastępowanie zamiast dublowania). `needsExactAlarms` - czy jest odcinek godzinowy z powiadomieniem.
- `notify/`: `NotificationChannels` (2 kanały), `NotificationTexts` (treści ze SPEC.md), `AlarmScheduler` (klucz w
  `data` intencji, lista ustawionych kluczy w `noBackupFilesDir`, stare są anulowane; bez zgody na dokładne alarmy
  -> niedokładne), `AlarmReceiver`, `RescheduleReceiver` (restart, zmiana czasu/strefy, aktualizacja aplikacji,
  zmiana zgody na dokładne alarmy), `RescheduleWorker` (Hilt + WorkManager, uruchamiany od razu albo codziennie),
  `NotificationSync` (każda zmiana cykli/faz -> planowanie), `NotificationScheduler`, `Permissions`.
- **Limit 200 alarmów:** Android pozwala na ok. 500 alarmów na aplikację. Bardzo krótkie cykle (np. 4 min) dałyby
  tysiące w 7 dni, więc planowane jest 200 najbliższych, a ostatni z nich po zadziałaniu planuje od nowa.
- `ui/permissions/PermissionGate`: prośby w momencie pierwszej potrzeby, każda raz (flagi w DataStore);
  potem z ekranu Ustawień. `ui/navigation/DeepLink`: dotknięcie powiadomienia (nakładanie -> wyszukiwanie
  z momentem `SearchTime.Moment`, wejście -> szczegóły cyklu).
- **Uprawnienia WorkManagera:** biblioteka sama dodawała `WAKE_LOCK`, `ACCESS_NETWORK_STATE`, `FOREGROUND_SERVICE`
  (było tak od kroku 1). Usunięte w manifeście (`tools:node="remove"`), bo nie ma ich na liście z CLAUDE.md i nie są
  potrzebne (bez ograniczeń sieci, bez usług pierwszoplanowych). W scalonym manifeście zostaje jeszcze
  `pl.syzygy.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` - wewnętrzne uprawnienie androidx dostępne tylko dla samej
  aplikacji (poziom signature), nie widać go w systemie.

## Krok 5 - co jest gdzie

- `domain/search/SearchTime.kt`: teraz / dzień / zakres dni -> przedział czasu.
- `PhaseSearch.search` patrzy o jeden okres szerzej w obie strony, żeby pokazać cały pobyt w fazie (kilka odcinków
  z rzędu, także przez granicę okresu), a nie tylko część w zakresie. `alwaysInPhase` = cykl ma tylko tę fazę.
  `PhaseSearch.countsAt` - liczniki dla zakładki Fazy (te same zasady: bez archiwum, z wyciszonymi).
- `ui/search/`: `SearchViewModel` (faza z trasy albo pierwsza), `SearchScreen` (własny nagłówek w wyborze zakresu,
  bo domyślny łamał polskie słowa). Wyniki: max 5 przedziałów + "i jeszcze N".
- `ui/format/rangeText`: zakres jako jeden tekst, jeden dzień bez powtórzenia.

## Krok 4 - co jest gdzie

- `domain/time/CycleStatus.kt`: `CycleStatusCalculator.status` (bieżące wystąpienie, następna zmiana fazy, odliczanie
  do startu), `upcomingChanges` (pomija kolejne odcinki tej samej fazy), `periodAt`.
- `ui/common/NowTicker.kt`: `Clock.minuteTicker()` - "teraz" odświeżane co pełną minutę.
- `ui/cycles/`: `TimelineWindows.kt` (okna: tydzień = 1 dzień wstecz + 7, miesiąc = 3 + 30, rok = 30 + 365),
  `CyclesViewModel` (wybór okna na ekranie nadpisuje domyślne z ustawień do końca życia ekranu), `CyclesScreen`.
- `ui/details/`: `CycleDetailsViewModel` + `CycleDetailsScreen` (podsumowanie, banery, "Teraz" do końca fazy,
  oś okresu, odcinki, 5 najbliższych zmian, menu: wycisz / archiwizuj / eksport JSON z kroku 8).

## Krok 3 - co jest gdzie

- `data/db/Mappers.kt`: encje <-> modele domenowe. `data/repository/`: `PhaseRepository` (usuwanie z zastępstwem
  w jednej transakcji), `CycleRepository` (zapis cyklu z odcinkami w transakcji, nowy cykl na koniec listy).
- `ui/format/`: `DurationUnit`, `DurationInput` (liczba + jednostka -> minuty), formatowanie dat po polsku,
  `formatRange` (koniec zakresu pełnodniowego pokazany jako ostatni dzień).
- `ui/phases/`: `PhaseDraft` (walidacja: nazwa, unikalna nazwa bez względu na wielkość liter, próg >= 2,
  wyprzedzenie), `PhaseStyle` (14 kolorów, 24 emoji), `PhaseEditorDialog` (wspólny dla katalogu i formularza),
  `PhasesScreen` + `PhasesViewModel`.
- `ui/cycleform/`: `CycleDraft` (czysta logika formularza, pilnuje "wypełnia resztę"), `CycleFormViewModel`
  (podgląd: pierwszy okres cyklu stałego albo bieżący okres kalendarzowego), `CycleFormScreen`.
- `AppLocale`: aplikacja zawsze działa po polsku (odmiana liczebników); w `bundle` wyłączony podział językowy.

## Silnik czasu (pakiet `domain`)

- `model/`: `Phase`, `Cycle`, `Segment`, `Occurrence`, `TimeInterval`, `Overlap`, `OverlapSlice`.
  Kolejność odcinków = kolejność na liście `Cycle.segments`.
- `time/TimeEngine`: `occurrences(cycle, from, to)` (wystąpienia przecinające [from, to), nieprzycięte),
  `occurrenceAt`, `isActive`, `phaseIntervals` (scala sąsiednie odcinki tej samej fazy, także przez granicę okresu),
  `nextEntry` (pierwsze wejście ściśle po danym momencie), `periodStart`.
- `time/OverlapDetector`: sweep line, `detect(cycles, phases, from, to)` i `activeAt`. Wyciszone i zarchiwizowane cykle
  nie liczą się. Epizod ma `slices` (kto i kiedy), flagi `startsBeforeRange` / `endsAfterRange`.
- `search/PhaseSearch`: cykle w fazie w zakresie + następne wejście. Pomija zarchiwizowane, wyciszone uwzględnia.
- `validation/CycleValidator`: lista błędów (`CycleValidationError`), UI mapuje je na teksty.
- `time/LocalTimes.kt`: `Clock.localNow()`, `LocalDateTime.toInstantIn(zone)` (dziura wiosną -> przesunięcie do przodu,
  powtórzona godzina jesienią -> wcześniejszy moment).

## Decyzje techniczne

- **Wersje:** AGP 9.5.3 (wbudowany Kotlin), Gradle 9.9.3, Compose BOM 2026.12.00, `compileSdk` 37.1, `targetSdk` 37,
  `minSdk` 26.
- **Kotlin 2.4.21, nie 2.5.0:** Hilt 2.61 czyta metadane Kotlina tylko do 2.4. Lint `NewerVersionAvailable` - celowo.
- **Identyfikatory:** UUID jako `String`.
- **`CalendarEntry` w osobnej bazie** (`calendar.db`): Auto Backup wyklucza pliki, nie tabele.
- **Usuwanie fazy:** klucz obcy `RESTRICT`; przed usunięciem `SegmentDao.reassignPhase`.
- **Czas lokalny:** arytmetyka na `LocalDateTime`, więc przy zmianie czasu faza o 8:00 zostaje o 8:00, a zmienia się
  tylko rzeczywista długość odcinka (noc 7 h / 9 h). Wystąpienia są w czasie lokalnym; na `Instant` zamienia się
  dopiero przy alarmach.
- **"Cały dzień":** walidacja wymaga, żeby odcinek zaczynał się o północy i trwał pełne dni; cykl stały z takimi
  odcinkami musi startować o północy i mieć długość w pełnych dniach. Silnik liczy je tak samo jak inne.
- **Cykl kalendarzowy:** ostatni odcinek zawsze wypełnia resztę (walidacja wymaga flagi). Odcinki przed nim muszą być
  krótsze (ściśle) niż 7 / 28 / 365 dni, żeby ostatni dostał coś także w najkrótszym okresie.
- **Cykl stały:** odcinek "wypełnia resztę" może być w dowolnym miejscu.
- **Wyciszone cykle** nie liczą się do nakładań nigdzie (także pasek "Teraz"); wyszukiwanie je uwzględnia.
  Potwierdzone przez użytkownika po kroku 2 (razem z zasadami "cały dzień" i "ściśle krótsze niż okres").
- **Ikony faz to emoji** (`PhaseStyle.icons`), pole `icon` przechowuje sam znak.
- **Uprawnienie powiadomień** (krok 6) trzeba będzie prosić przy pierwszym zaznaczeniu flagi powiadomień
  w `PhaseEditorDialog`.
- **Testy repozytoriów:** Robolectric (wybór użytkownika, wariant A) + `androidx.test:core`, tylko w testach.
  Baza Room w pamięci (`data/repository/InMemoryDb.kt`), działa w zwykłym `testDebugUnitTest` bez emulatora.
  `src/test/resources/robolectric.properties` ustawia zwykłe `Application` zamiast klasy z Hilt.
- **Testy** zawsze w strefie `Pacific/Kiritimati` (UTC+14, ustawione w `app/build.gradle.kts`), żeby wyłapać
  zależność od strefy komputera.

## Środowisko

- `JAVA_HOME` i `ANDROID_HOME` są w profilu użytkownika, ale bieżąca sesja VS Code ich nie widzi. Przed `gradlew`:
  `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; $env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"`
- `adb`: `$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe`. Użytkownik nie ma telefonu z Androidem:
  UI sprawdzamy na emulatorze `Medium_Phone_API_37.0` (Android 37, angielski system), uruchamianym bez okna:
  `emulator -avd Medium_Phone_API_37.0 -no-window -no-audio -no-boot-anim -no-snapshot-save`.
  Ewentualnie APK dla testera z Androidem.

## Blokery

Brak.
