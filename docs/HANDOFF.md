# HANDOFF

branch: phase-1-skeleton
step: 1 - szkielet projektu (zrobione, czeka na "dalej")
updated: 2026-12-10

## Stan

Krok 1 z `CLAUDE.md` gotowy: Gradle z version catalog, Hilt, Navigation Compose (dwie zakładki + Ustawienia),
Room z encjami, DataStore na ustawienia, pliki `.gitattributes`, `.gitignore`, `.editorconfig`.
`testDebugUnitTest`, `assembleDebug` i `lintDebug` przechodzą (4 testy).

## Następny krok

Krok 2: silnik czasu w `pl.syzygy.domain` - modele domenowe, `occurrences(cycle, from, to)`, wykrywanie nakładań
(sweep line), walidacja odcinków, pełny zestaw testów z `CLAUDE.md`. Po kroku 2 pokazać listę testów i wynik.

## Decyzje techniczne

- **Wersje:** AGP 9.5.3 (wbudowany Kotlin, bez pluginu `kotlin-android`), Gradle 9.9.3, Compose BOM 2026.12.00.
  `compileSdk` 37.1 (Compose 1.13 tego wymaga), `targetSdk` 37, `minSdk` 26.
- **Kotlin 2.4.21, nie 2.5.0:** Hilt 2.61 czyta metadane Kotlina tylko do 2.4. Podnieść, gdy wyjdzie nowszy Hilt.
  Lint zgłasza to jako `NewerVersionAvailable` - celowo.
- **Identyfikatory:** UUID jako `String` we wszystkich encjach, bo eksport/import JSON dopasowuje po UUID.
- **`CalendarEntry` w osobnej bazie** (`calendar.db`, `CalendarDatabase`): Auto Backup wyklucza pliki, nie tabele,
  więc tylko tak da się wykluczyć same mapowania kalendarza. Główna baza to `syzygy.db`.
  Reguły Auto Backup dochodzą w kroku 8.
- **Usuwanie fazy:** klucz obcy `segment.phase_id` z `RESTRICT`; przed usunięciem `SegmentDao.reassignPhase`.
- **Czas:** `DeviceClock` (w `domain.time`) czyta bieżącą strefę telefonu przy każdym wywołaniu; wstrzykiwany jako
  `java.time.Clock` z `di/AppModule`. Daty w bazie jako tekst ISO bez strefy (`LocalDateTime`).
- **Ikony:** własne wektory w `res/drawable`, bez biblioteki `material-icons`.
- **Pakiet `di`:** moduły Hilt (poza tabelą pakietów w `CLAUDE.md`, ale nic nie łamie).

## Środowisko

- `JAVA_HOME` i `ANDROID_HOME` są ustawione w profilu użytkownika, ale bieżąca sesja VS Code ich nie widzi
  (użytkownik nie restartuje VS Code). W PowerShell ustawiać ręcznie przed `gradlew`:
  `$env:JAVA_HOME='C:\Program Files\Android\Android Studio\jbr'; $env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"`
- `adb`: `$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe`. Telefon jeszcze nie podłączony (potrzebny od kroku 3).

## Blokery

Brak.
