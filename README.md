# Clock

A minimalist native Android (Kotlin) clock and alarm app with a pure-black interface.

- Clock and Alarm screens.
- One-time and weekly repeating alarms with optional labels.
- Tap an alarm to edit it, long-press to delete it.

## Build

With Java 17, the Android SDK and Gradle 9.5.1:

```sh
gradle -p android assembleRelease
```

GitHub Actions builds the APK and uploads it as an artifact. Release builds use the debug signing key.
