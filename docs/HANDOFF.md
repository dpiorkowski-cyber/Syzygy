# HANDOFF

branch: phase-2-time-engine
step: 2 - silnik czasu (zrobione, czeka na "dalej")
updated: 2026-12-10

## Stan

- Krok 1 (szkielet) na gałęzi `phase-1-skeleton`.
- Krok 2 (silnik czasu) na gałęzi `phase-2-time-engine`, odgałęzionej od `phase-1-skeleton`.
  `testDebugUnitTest` (61 testów), `assembleDebug` i `lintDebug` przechodzą.
- Nic nie jest jeszcze zmergowane do `main`.

## Następny krok

Krok 3: katalog faz i formularz cyklu z walidacją i podglądem osi. Wymaga: mapowania encji Room na modele domenowe
(`data`), repozytoriów, ViewModeli, ekranów, tekstów błędów walidacji w `strings.xml`.
Po kroku: instalacja na telefonie i zrzut ekranu (telefon musi być podłączony).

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
- **Testy** zawsze w strefie `Pacific/Kiritimati` (UTC+14, ustawione w `app/build.gradle.kts`), żeby wyłapać
  zależność od strefy komputera.

## Środowisko

- `JAVA_HOME` i `ANDROID_HOME` są w profilu użytkownika, ale bieżąca sesja VS Code ich nie widzi. Przed `gradlew`:
  `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; $env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"`
- `adb`: `$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe`. Telefon jeszcze nie podłączony (potrzebny od kroku 3).

## Blokery

Brak. Od kroku 3 potrzebny telefon przez USB.
