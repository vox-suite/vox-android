# Vox Android

Vox Android brings the Vox assistant and Timeline to your phone. Talk to the assistant, browse your activity, and choose which phone signals to contribute. The app uses Kotlin and Jetpack Compose, with [Vox Core](https://github.com/vox-suite/vox-core) serving account data and [Bridge](https://github.com/vox-suite/vox-bridge) handling live audio.

## Phone experience

The four bottom tabs open Today, Timeline, Tasks and Library. The center microphone starts voice setup or a call. Today also offers text input. Library contains meeting notes and transcripts, linked account status, the map and account settings. Manage connections in Vox Desktop. Location and microphone access are optional.

`HomeScreen.kt` owns navigation and call lifecycle. `phoneui/Pages.kt` selects each destination. The phone screens share Material 3 components in `phoneui/Design.kt` and use `phoneui/Workspace.kt` for Core requests. See [Timeline behavior](docs/timeline.md) for the activity cache.

With both Supabase settings present, the app exchanges the Google ID token with Supabase and uses the connector API. Without both settings it expects the legacy mobile server. Only that server provides the older Spaces, Pulse, Projects, Updates and connection editor screens.

## Get started from source

1. Open this checkout in Android Studio. Install Android SDK 37 for compilation and use an emulator or device running Android 8.0 (API 26) or newer. The project uses Java 17 language settings and the checked-in Gradle wrapper. For terminal builds, make a JDK available through `JAVA_HOME` or `PATH`.
2. Keep the `sdk.dir` line that Android Studio writes to `local.properties`. For Google sign-in, add the web OAuth client ID and the Supabase URL and public key for your development project. Point the app at your development API and Bridge origins when testing backend changes.
3. Choose a device and run **app** in Android Studio, or build and install from a terminal:

```sh
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

| `local.properties` setting | Purpose |
| --- | --- |
| `GOOGLE_WEB_CLIENT_ID` | Google OAuth web client ID for sign-in. |
| `VOX_SUPABASE_URL` | Supabase Auth project URL. |
| `VOX_SUPABASE_ANON_KEY` | Public project key. |
| `VOX_API_BASE_URL` | Core origin. Defaults to `https://api.callvox.in`. |
| `VOX_BRIDGE_BASE_URL` | Bridge origin. Defaults to the Core origin. |

Run local unit tests with `./gradlew :app:testDebugUnitTest`. Keep server secrets out of `local.properties`, because the settings above are compiled into the app. See [`app/build.gradle.kts`](app/build.gradle.kts) for the current SDK and configuration settings.

Run the UI suite with `./gradlew :app:connectedDebugAndroidTest` on a test device. `PhoneUiTest` uses sample data and saves previews in the app cache. Authenticated sync and live calls need separate testing with a configured account.
