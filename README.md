# AudioBox

A premium offline Android audio player built with Kotlin and Jetpack Compose.

## Current foundation
- Pure black and emerald Material 3 theme.
- MediaStore-based local audio discovery.
- Runtime permission handling for local audio access.
- Compose library screen with scan, loading, empty and error states.
- AndroidX Media3 ExoPlayer and MediaSessionService foundation.

## Project requirements
- Android Studio with Android SDK 37.
- JDK 11 or the Gradle JDK configured by Android Studio.
- Android Gradle Plugin and Kotlin versions managed in `gradle/libs.versions.toml`.

## Build
Open the project in Android Studio and allow Gradle sync to complete. From the project root, run:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

## Development workflow
Feature work is developed on remote feature branches and submitted for local testing before merging.
