# TvTracker Architecture

Single-module Android app (`app/`) using Kotlin, Jetpack Compose (Material 3), Navigation Compose, Room, Retrofit/OkHttp, and Coil.

## Build & Config
- `app/build.gradle.kts` & `gradle/libs.versions.toml`: `applicationId = "com.tvtracker.app"`, `minSdk = 26`, `targetSdk = 36`, `compileSdk = 37`, `versionCode = 1`, `versionName = "1.0"`.
- Build/test command: `JAVA_HOME=/opt/android-studio/jbr ./gradlew testDebugUnitTest assembleDebug`

## Package Map (`app/src/main/java/com/tvtracker/app/`)
- **Entry & DI:** `TvTrackerApplication.kt` (`AppContainer`), `MainActivity.kt` (`MainTab`, `Routes`, `NavHost` with directional horizontal slide transitions and animated `TopAppBar`/`NavigationBar` visibility).
- **Local Data (`data/local/`):**
  - `Entities.kt`: `ShowEntity` (`shows`, `isFollowing`, `isDropped`), `EpisodeEntity` (`episodes`, `userRating` 1..10, `notifiedAvailable`), `NotificationEntity` (`notifications`).
  - `Daos.kt`: `ShowDao`, `NotificationDao`.
  - `TvTrackerDatabase.kt`: Room DB `"tv_tracker.db"`, `version = 3`, `MIGRATION_1_2`, `MIGRATION_2_3` (no destructive migration).
  - `AppSettingsStore.kt`: `SharedPrefsSettingsStore` (`"tv_tracker_settings"` — test button toggle & per-`ShowCategory` notification filter).
- **Backup (`data/backup/`):**
  - `BackupCodec.kt`: `TvTrackerBackup` (`formatVersion = 1`) serialized as UTF-8 `tvtracker-backup.json` inside a `.zip` archive via `java.util.zip`.
  - `BackupStorageHelper.kt`: `FileProvider` (`${applicationId}.fileprovider`, `res/xml/file_paths.xml`) share intent + SAF `CreateDocument`/`OpenDocument` stream helpers.
- **Remote API (`data/remote/`):**
  - `TvMazeApi.kt`: base URL `https://api.tvmaze.com/` (no API key). Endpoints: `search/shows`, `shows?page=`, `schedule?date=`, `schedule/web?date=`, `shows/{id}?embed=episodes`.
  - `TvMazeModels.kt`: DTOs including `TvMazeShowDto.weight` and `TvMazeScheduleItemDto` (normalizes `show` vs `_embedded.show`).
- **Repository (`data/repository/`):**
  - `TvTrackerRepository.kt`: startup episode sync (syncs episodes for all followed shows, creates notifications only for `ShowCategory` values enabled in `AppSettingsStore`), follow/unfollow, drop/restore, episode/season watched+rating updates, and Discover lists (`getDiscoverShows(DiscoverCategory)` with session-cached recent schedule pool for `TRENDING` and `NEW_RELEASES`, excluding daily `News`/`Talk Show`/`Game Show`/`Sports`/`Variety`, plus `TOP_RATED` from `shows?page=0`).
- **Domain (`domain/`):**
  - `ShowDomain.kt`: `ShowCategory` (`WATCHING`, `TO_WATCH`, `UP_TO_DATE`, `COMPLETED`, `DROPPED`), `DiscoverCategory` (`TRENDING`, `NEW_RELEASES`, `TOP_RATED`), `ShowClassifier` (incl. `pickRandomToWatch`), `WatchStats`.
  - `TvMazeMapper.kt`: DTO-to-entity mapping, HTML cleanup, HTTPS URL normalization, sync diffing.
- **Notifications (`notifications/`):**
  - `EpisodeNotificationHelper.kt`: channel `"tv_tracker_new_episodes"`, uses monochrome `R.drawable.ic_notification` + brand red accent `0xFFD30D1E`.
- **UI (`ui/`):**
  - `TvTrackerViewModel.kt`: `showsState`, `syncState`, `discoverState`, `notifications`, `settings`.
  - `screens/`: `WatchNextScreen.kt` (cards slide horizontally via `AnimatedContent` on `episode.id` + `LazyColumn` `animateItem`), `MyShowsScreen.kt` (4 sub-tabs with `PrimaryScrollableTabRow` + `AnimatedContent` slide, including `Odrzucone` and random `TO_WATCH` picker dialog in `Do obejrzenia`), `DiscoverScreen.kt` (search + `FilterChip` categories), `StatsScreen.kt`, `ShowDetailScreen.kt` (episode/season progress, ratings, follow & drop/restore actions), `NotificationsScreen.kt`, `SettingsScreen.kt` (per-category notification toggles, `.zip` backup share/save/import with confirmation dialog, & test tools).
  - `components/`: `EpisodeDialogs.kt` (`RateEpisodeDialog`, `RateSeasonDialog`, `EpisodeDetailsDialog`), `CommonComponents.kt`.
  - `theme/Theme.kt`: dark color scheme (`TvYellow`, `TvBg`, `TvSurface`).

## Assets & Tests
- Launcher icons generated from root `icon.png` into `app/src/main/res/mipmap-*` + `drawable/ic_launcher_background.xml`. Monochrome notification icons in `app/src/main/res/drawable-*/ic_notification.png`.
- Unit tests (`app/src/test/java/com/tvtracker/app/`): `domain/ShowClassifierTest.kt`, `domain/TvMazeMapperTest.kt` (uses in-memory fake DAOs and `FakeTvMazeApi`), `data/backup/BackupCodecTest.kt`.
