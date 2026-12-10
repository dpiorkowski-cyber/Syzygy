# Syzygy - instrukcje dla Claude Code

Syzygy to natywna aplikacja na Androida do śledzenia powtarzalnych cykli, ich faz i nakładania się faz między cyklami.
Pełna specyfikacja jest w `SPEC.md` i jest jedynym źródłem prawdy. Jeśli coś w kodzie przeczy `SPEC.md`, zatrzymaj się i zapytaj.

## Komunikacja

- Pisz do mnie po polsku, prosto i konkretnie. Nie jestem programistą z zawodu: tłumacz decyzje techniczne w 1-2 zdaniach.
- Nie używaj długich myślników (em dash), tylko zwykłego "-".
- Gdy decyzja nie wynika ze `SPEC.md`, daj mi 2-3 opcje z krótką analizą i swoją rekomendacją, a ja wybieram.

## Środowisko

- System: Windows, edytor: Visual Studio Code z rozszerzeniem Claude Code. Terminal: PowerShell.
- Android SDK: `%LOCALAPPDATA%\Android\Sdk` (zmienna `ANDROID_HOME`), zainstalowany przez Android Studio. Android Studio służy tylko do SDK i emulatora, kod edytujemy w VS Code.
- JDK: JBR z Android Studio, `C:\Program Files\Android\Android Studio\jbr` (zmienna `JAVA_HOME`).
- Projekt leży w krótkiej ścieżce bez spacji, np. `C:\dev\syzygy`, żeby uniknąć problemów z długimi ścieżkami w Gradle.
- Telefon podłączony przez USB z debugowaniem. Sprawdzenie: `adb devices`.
- VS Code nie ma podglądu Compose. UI sprawdzamy na telefonie albo emulatorze (patrz "Sprawdzanie UI").

## Polecenia (PowerShell)

```powershell
.\gradlew.bat assembleDebug                      # budowa APK
.\gradlew.bat testDebugUnitTest                  # wszystkie testy jednostkowe
.\gradlew.bat :app:testDebugUnitTest --tests "*TimeEngine*"   # tylko silnik czasu
.\gradlew.bat lintDebug                          # lint
.\gradlew.bat installDebug                       # instalacja na telefonie
.\gradlew.bat --stop                             # zatrzymanie demona Gradle
adb logcat --pid=$(adb shell pidof -s pl.syzygy)  # logi aplikacji
```

Po każdej zmianie w kodzie uruchom co najmniej `testDebugUnitTest` i `assembleDebug`. Nie zgłaszaj kroku jako skończonego, jeśli któreś z nich nie przechodzi.

Gdy build pada z błędem zablokowanego pliku (typowe na Windows), uruchom `.\gradlew.bat --stop` i spróbuj ponownie, zanim zaczniesz zmieniać kod.

Używaj składni PowerShell, nie bash: `;` zamiast `&&` w starszych wersjach, `$env:NAZWA` zamiast `$NAZWA`, ścieżki z `\`.

## Sprawdzanie UI

Po krokach z interfejsem (3, 4, 5) zainstaluj aplikację, przejdź do zmienionego ekranu i zrób zrzut ekranu:

```powershell
adb shell screencap -p /sdcard/screen.png
adb pull /sdcard/screen.png .\screenshots\screen.png
```

Obejrzyj zrzut i porównaj ze `SPEC.md`, zanim zgłosisz krok jako skończony. Nie używaj `adb exec-out ... > plik` w PowerShell, bo psuje pliki binarne. Katalog `screenshots/` jest w `.gitignore`.

## Kolejność pracy

Budujemy całość w jednym wydaniu, ale dokładnie w tej kolejności. Jeden krok na raz. Po każdym kroku: testy, commit, krótkie podsumowanie dla mnie i czekasz na moje "dalej".

1. Szkielet projektu: Gradle z version catalog (`libs.versions.toml`), Hilt, Navigation Compose, baza Room z encjami, `.gitattributes`, `.gitignore`, `.editorconfig`
2. Silnik czasu z pełnym zestawem testów jednostkowych (patrz niżej)
3. Katalog faz i formularz cyklu z walidacją i podglądem osi
4. Ekran główny, pasek "Teraz", wspólna oś czasu, szczegóły cyklu
5. Zakładka Fazy i wyszukiwanie z czasem
6. Planer powiadomień, uprawnienia, odbiorniki restartu i zmiany czasu
7. Eksport do kalendarza (CalendarContract)
8. Eksport i import JSON, reguły Auto Backup
9. Kombinacje faz (model, migracja bazy 1 -> 2, okna, ekrany, powiadomienia, JSON)
10. Dzienne podsumowanie
11. Import startu cyklu z kalendarza
12. Widżet (RemoteViews, bez nowych bibliotek)
13. Wersja release podpisana kluczem właściciela, APK i lista testów dla testera

Po kroku 2 pokaż mi listę testów i ich wynik, zanim przejdziesz do UI.

## Architektura

MVVM: ekrany Compose czytają `StateFlow` z ViewModeli, ViewModele korzystają z repozytoriów i silnika czasu.

| Pakiet | Zawartość |
| --- | --- |
| `domain` | Czysty Kotlin, zero importów `android.*`: silnik czasu, wykrywanie nakładań, wyszukiwanie, walidacja |
| `data` | Encje i DAO Room, repozytoria, DataStore |
| `notify` | Planer, `BroadcastReceiver`y alarmów, restartu, zmiany czasu i strefy, kanały |
| `calendar` | Kalendarz "Syzygy" przez CalendarContract |
| `backup` | Eksport/import JSON (kotlinx.serialization), reguły Auto Backup |
| `ui` | Ekrany Compose (Material 3), nawigacja, ViewModele |

Stack: Kotlin, Jetpack Compose + Material 3, Navigation Compose, Room (KSP), DataStore, WorkManager, AlarmManager, Hilt, kotlinx.serialization, java.time. `minSdk 26`, `targetSdk` najnowszy stabilny.

## Nazewnictwo

Kod i identyfikatory po angielsku, wszystkie teksty w UI po polsku w `strings.xml` (żadnych tekstów zaszytych w kodzie).

| SPEC.md | Kod |
| --- | --- |
| Faza | `Phase` |
| Cykl | `Cycle` |
| Odcinek | `Segment` |
| Wystąpienie odcinka | `Occurrence` |
| Nakładanie | `Overlap` |
| Cykl o stałej długości / kalendarzowy | `TimeType.FIXED` / `TimeType.CALENDAR` |
| Jednostka kalendarzowa | `CalendarUnit.WEEK / MONTH / YEAR` |
| WpisKalendarza | `CalendarEntry` |
| Kombinacja / WarunekKombinacji / okno kombinacji | `Combination` / `CombinationCondition` / `CombinationWindow` |

Package aplikacji: `pl.syzygy` (do zmiany przed pierwszym commitem, jeśli zechcę).

## Silnik czasu - zasady

- Wszystko opiera się na jednej funkcji: `occurrences(cycle, from, to): List<Occurrence>`. Oś czasu, pasek "Teraz", wyszukiwanie, powiadomienia i kalendarz korzystają tylko z niej i z wykrywania nakładań.
- Czas pobieraj wyłącznie przez wstrzyknięty `java.time.Clock`. Nigdy `System.currentTimeMillis()` ani `LocalDateTime.now()` bez argumentu. Dzięki temu testy mogą ustawić dowolną datę.
- Obliczenia na czasie lokalnym (`LocalDateTime`) w strefie telefonu. Czasy trwania w minutach. Odcinek "cały dzień" ma granice o północy.
- Cykl stały: pozycja = (teraz - start) mod długość. Przed startem cykl jest nieaktywny.
- Cykl kalendarzowy: okres od poniedziałku 0:00, 1. dnia miesiąca albo 1 stycznia. Ostatni odcinek wypełnia resztę. Odcinki przed nim muszą zmieścić się w 7 / 28 / 365 dniach.
- Nakładanie: sweep line po wystąpieniach wszystkich cykli, licznik cykli per faza, nakładanie trwa przy liczniku >= próg fazy.

Obowiązkowe przypadki testowe (JUnit, w `domain`):

- miesiące 28, 29, 30 i 31 dni, 29 lutego w roku przestępnym i zwykłym
- zmiana czasu w Polsce: ostatnia niedziela marca i października (`Europe/Warsaw`)
- cykl przed datą startu, cykl stały dłuższy niż rok
- odcinek "wypełnia resztę" i odcinek "cały dzień"
- ta sama faza kilka razy w jednym cyklu
- nakładanie 3 cykli przy progu 2 i przy progu 3, cykl wyciszony nie liczy się do nakładań
- walidacja: odcinki cyklu kalendarzowego za długie dla najkrótszego okresu

Testy nie mogą zależeć od strefy czasowej komputera: zawsze ustawiaj `ZoneId` i `Clock` jawnie.

## Twarde zasady

- **Bez uprawnienia `INTERNET`.** Żadnej analityki, crash reportingu ani bibliotek, które wymagają sieci.
- Nie dodawaj nowych zależności spoza listy w "Architektura" bez pytania.
- Uprawnienia tylko te: `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `READ_CALENDAR`, `WRITE_CALENDAR`. Każde proszone w momencie, gdy funkcja jest pierwszy raz potrzebna, nigdy na starcie aplikacji.
- `SCHEDULE_EXACT_ALARM` tylko gdy istnieje odcinek godzinowy. Odcinki "cały dzień" używają niedokładnych alarmów.
- Alarmy mają stabilne identyfikatory, więc ponowne planowanie nadpisuje stare zamiast je dublować.
- Auto Backup obejmuje bazę i ustawienia, ale wyklucza tabelę `CalendarEntry`.
- Migracje Room zawsze jawne, bez `fallbackToDestructiveMigration`.
- Nie zmieniaj `SPEC.md` bez mojej zgody. Jeśli coś w specyfikacji okaże się niewykonalne, opisz problem i zaproponuj opcje.

## Git

- `.gitattributes`: `gradlew` z końcami linii LF, `*.bat` z CRLF, reszta `* text=auto`. Bez tego skrypt `gradlew` psuje się na innych systemach i w CI.
- Jeden commit na krok albo logiczną część kroku, w stylu Conventional Commits po angielsku (`feat(domain): add occurrence calculation`).
- Nie commituj `local.properties`, plików kluczy (`*.jks`, `*.keystore`), katalogów `build/`, `.gradle/` ani `screenshots/`.
