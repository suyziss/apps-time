# Apps Time

Android screen-time tracker built with Kotlin and Jetpack Compose.

## Requirements
- Android Studio with JDK 17
- Android SDK 35
- Minimum Android version: Android 10 (API 29)

## Build
Open the project in Android Studio and run the `app` configuration, or use:

```bash
gradle assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

## Usage access
Apps Time uses Android's `UsageStatsManager`. The user must enable Usage access for Apps Time in Android Settings before usage data can be displayed.
