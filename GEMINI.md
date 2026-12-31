# TvTracker — Project Guide

Kotlin + Jetpack Compose Android app (`com.tvtracker.app`, Polish UI) tracking TV series via TVMaze API.

## Fast Context
- Before scanning directories, read [ARCHITECTURE.md](ARCHITECTURE.md) for the file map, DB schema, and API layout.
- Build & unit tests (requires Android Studio JBR, Java 17+):
  ```bash
  JAVA_HOME=/opt/android-studio/jbr ./gradlew testDebugUnitTest assembleDebug
  ```

## Critical Rules
- **Preserve user data:** `TvTrackerDatabase` (`tv_tracker.db`, `version = 3`) intentionally omits `fallbackToDestructiveMigration()`. Any schema change MUST increment the version and add an explicit `Migration(...)`. Keep `applicationId = "com.tvtracker.app"`.
- **Notification icon:** Use monochrome `R.drawable.ic_notification` (`EpisodeNotificationHelper.kt`), never a full-color launcher mipmap, for `setSmallIcon`.
- **UI language:** All user-facing strings are in Polish.
