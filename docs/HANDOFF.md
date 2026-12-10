# HANDOFF

branch: phase-5-phases-search
step: 5 - zakładka Fazy i wyszukiwanie (zrobione)
updated: 2026-12-10

## Stan

- Gałęzie idą łańcuchem: `phase-1-skeleton` -> ... -> `phase-4-main-screen` -> `phase-5-phases-search`.
  Nic nie jest jeszcze zmergowane do `main`.
- Krok 5: 107 testów, `assembleDebug` i `lintDebug` przechodzą. UI sprawdzone na emulatorze: licznik "N cykli teraz"
  na zakładce Fazy, wyszukiwanie z trzech wejść (chip w pasku "Teraz", licznik na zakładce Fazy, lupa na górnym
  pasku), tryby teraz / dzień / zakres, cykl z jedną fazą ("cały czas w tej fazie").
- Na emulatorze cykl "Sen" ma teraz fazę Szczyt (zmienione do testu nakładań).

## Następny krok

Krok 6: planer powiadomień (AlarmManager, stabilne identyfikatory, dokładne alarmy tylko dla odcinków godzinowych),
uprawnienia `POST_NOTIFICATIONS` / `SCHEDULE_EXACT_ALARM` proszone przy pierwszej potrzebie (flaga w
`PhaseEditorDialog`), odbiorniki restartu, zmiany czasu i strefy, kanały.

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
  oś okresu, odcinki, 5 najbliższych zmian, menu: wycisz / archiwizuj).
- Eksport pojedynczego cyklu do JSON (akcja ze `SPEC.md` w szczegółach) dojdzie w kroku 8.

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
