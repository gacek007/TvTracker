# TvTracker

**TvTracker** to aplikacja mobilna na system Android (interfejs w języku polskim) do śledzenia postępów w oglądaniu seriali telewizyjnych. Dane o serialach i odcinkach pobierane są z otwartego API [TVMaze](https://www.tvmaze.com/api) (nie wymaga klucza API), a postępy i oceny zapisywane są lokalnie w bazie Room.

## Główne funkcje

- **Następne do obejrzenia** – lista kolejnych nieobejrzanych odcinków śledzonych seriali z szybkim oznaczaniem obejrzenia i oceną.
- **Moje seriale** – automatyczna klasyfikacja seriali na kategorie (m.in. *W trakcie*, *Do obejrzenia*, *Na bieżąco*, *Zakończone*, *Odrzucone*) oraz losowanie serialu z listy *Do obejrzenia*.
- **Odkrywaj** – wyszukiwarka seriali oraz gotowe listy (*Na czasie*, *Nowości*, *Najwyżej oceniane*).
- **Szczegóły serialu** – podgląd sezonów i odcinków, oznaczanie pojedynczych odcinków lub całych sezonów jako obejrzane, wystawianie ocen (1–10), dodawanie do obserwowanych lub odrzucanie.
- **Powiadomienia i ustawienia** – lokalne powiadomienia o nowych dostępnych odcinkach z możliwością filtrowania powiadomień według kategorii seriali.
- **Lokalna kopia zapasowa (.zip)** – eksport bazy danych (seriale, obejrzane odcinki, oceny, powiadomienia) i ustawień do pliku `.zip` (przez systemowe okno *Udostępnij* lub zapis w wybranym folderze) oraz późniejszy import z pliku. Format `.zip` jest obsługiwany natywnie przez system Android i aplikację, bez konieczności instalowania zewnętrznych programów.
- **Statystyki** – podsumowanie obejrzanych odcinków, czasu i ocen.

## Stos technologiczny

- **Język:** Kotlin (`2.2.10`)
- **UI:** Jetpack Compose (Material 3), Navigation Compose
- **Lokalna baza danych:** Room (`tv_tracker.db`) + SharedPreferences (ustawienia)
- **Sieć i obrazy:** Retrofit, OkHttp, Gson, Coil
- **Asynchroniczność:** Kotlin Coroutines
- **Budowanie:** Gradle (Kotlin DSL), AGP `9.5.3`, KSP

## Wymagania

- **Android Studio** (zalecana najnowsza wersja z obsługą AGP 9.x i Kotlin 2.2)
- **JDK 17** lub nowszy (wbudowany JBR w Android Studio spełnia ten warunek)
- **Android SDK:** `compileSdk 37`, `targetSdk 36`, `minSdk 26` (Android 8.0+)
- Połączenie z internetem (pobieranie danych z `https://api.tvmaze.com/` oraz synchronizacja zależności Gradle przy pierwszym uruchomieniu)

## Jak uruchomić w Android Studio

1. **Sklonuj repozytorium** (lub otwórz lokalny folder projektu):
   ```bash
   git clone <adres-repozytorium>
   ```
2. **Otwórz projekt w Android Studio:**
   - Wybierz `File` → `Open...` i wskaż katalog główny projektu (`TvTracker`).
3. **Poczekaj na synchronizację Gradle (Gradle Sync):**
   - Android Studio automatycznie pobierze zależności i skonfiguruje projekt.
   - Jeśli pojawi się błąd wersji Javy, upewnij się w `Settings` → `Build, Execution, Deployment` → `Build Tools` → `Gradle`, że jako *Gradle JDK* ustawiony jest **JDK 17+** (np. wbudowany *JetBrains Runtime*).
4. **Wybierz urządzenie docelowe:**
   - Utwórz lub uruchom emulator z systemem Android 8.0 (API 26) lub nowszym, albo podłącz fizyczny telefon z włączonym debugowaniem USB.
5. **Uruchom aplikację:**
   - Wybierz konfigurację `app` na pasku narzędzi i kliknij przycisk **Run** (`Shift + F10`).

## Budowanie i testy z terminala

Projekt zawiera testy jednostkowe (m.in. `ShowClassifierTest` i `TvMazeMapperTest`). Aby uruchomić testy i zbudować pakiet debugowy APK:

```bash
JAVA_HOME=/opt/android-studio/jbr ./gradlew testDebugUnitTest assembleDebug
```

*(Jeśli JDK 17+ masz w innej lokalizacji, podmień wartość `JAVA_HOME` lub uruchom `./gradlew testDebugUnitTest assembleDebug`, jeśli domyślna Java w systemie to 17+.)*

## Struktura projektu

- `app/src/main/java/com/tvtracker/app/MainActivity.kt` – punkt wejścia UI i nawigacja
- `app/src/main/java/com/tvtracker/app/data/local/` – encje Room, DAO, baza danych i ustawienia
- `app/src/main/java/com/tvtracker/app/data/backup/` – serializacja kopii zapasowej do `.zip` (`BackupCodec`) i obsługa `FileProvider` / SAF (`BackupStorageHelper`)
- `app/src/main/java/com/tvtracker/app/data/remote/` – klient Retrofit dla TVMaze API i modele DTO
- `app/src/main/java/com/tvtracker/app/data/repository/` – repozytorium i synchronizacja odcinków
- `app/src/main/java/com/tvtracker/app/domain/` – logika biznesowa (klasyfikacja seriali, mapowanie, statystyki)
- `app/src/main/java/com/tvtracker/app/notifications/` – obsługa powiadomień o nowych odcinkach
- `app/src/main/java/com/tvtracker/app/ui/` – ViewModel, ekrany Compose, komponenty i motyw

Szczegółowy opis architektury znajduje się w pliku [ARCHITECTURE.md](ARCHITECTURE.md).
