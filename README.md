# Vox Android

Vox Android brings the Vox assistant and Timeline to your phone. Talk to the assistant, browse your activity, and choose which phone signals to contribute. The app uses Kotlin and Jetpack Compose, with [Vox Core](https://github.com/vox-suite/vox-core) serving account data and [Bridge](https://github.com/vox-suite/vox-bridge) handling live audio.

## Phone experience

The four bottom tabs open Today, Timeline, Tasks and Library. The animated center orb opens voice setup or starts a call. Today shows a live clock and the first usable highlight from Core’s Desktop Home response. A Timeline shortcut takes its place if Core has no highlight. The speech bubble opens text chat.

The 3D map uses OpenFreeMap tiles. Without a location fix it shows Chennai, the same fallback as Desktop, without a location marker. Dragging pauses the orbit. The play button recenters and resumes it. System animation settings and app visibility control automatic motion. Library contains meeting notes and transcripts, linked account status, the map and account settings. Manage connections in Vox Desktop. Location and microphone access are optional.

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

## Vox design on Android

The Android app uses native Compose screens. The default blue palette combines the shared Vox tokens with the light and charcoal surface overrides from Desktop. Choose Auto, Light or Dark and a blue, red or orange accent under **Settings → Appearance**. Auto follows Android. Legacy server screens retain their dark workspace.

Run `node tools/sync-brand.mjs` with Node 24, FFmpeg and img2webp when the palette or orb changes. Keep sibling checkouts of `vox-shared` and `vox-desktop` available for this command. The script reads the shared Kotlin theme, Desktop CSS and bundled orb assets, applies Desktop’s transparency pass and writes the palette, poster and animated WebP into Android resources. Commit these generated files with the relevant changes so ordinary builds need only this repository.

The adaptive launcher icon and splash use the orb poster. Android 9 and newer play the animation on selected surfaces while visible. Older devices and devices with system animations disabled use the poster.

## Meeting and call recordings

Open **Library → Meetings → Recordings** and select **Record meeting** to record room audio after getting consent. Allow microphone access. A foreground service keeps recording when the screen locks. If notifications are enabled, the recording notification also has a stop action. Removing Vox from Recents or signing out stops the meeting. A new Vox call cannot start while the meeting recorder is using the microphone.

During an active Vox call, select **Record Vox call** and confirm. The call recorder writes a stereo WAV using outgoing unmuted audio and incoming Vox playback. Ending the call also finishes its recording. Android phone calls and other apps’ calls are outside this capture path. Use **Import call or meeting audio** to copy an existing audio file up to 512 MB into the library.

**Transcribe and sync** is selected by default for new meetings. Clear it to keep a meeting on this phone. Confirming a Vox call recording or audio import also enables processing. Earlier recordings stay local until you select **Transcribe and sync**. Only record and upload with everyone's consent.

When online, Android sends 30-second audio chunks through Vox Core to its AI provider. Vox calls use separate microphone and playback tracks. Other recordings use one mixed track. Core receives the transcript first, then the AI recap as an update to the same meeting. Open **Recaps** for the transcript, overview, decisions, questions and action items. Imports use the import time. Processing supports up to two hours, 5,000 segments and 800 KB of transcript text and segment IDs.

WorkManager retries temporary failures using private checkpoints. Check **Recordings** for progress or retry manually. Original audio and checkpoints live in account-specific storage excluded from Android backups. Signing out hides recordings until that account signs in again. Deleting a recording cancels pending processing and removes the local copy. Synced Core records remain. Clearing app storage or uninstalling Vox removes all local recordings.

The microphone integration test requires a disposable signed-out Android emulator with API 33 or later, audio input disabled on the host and the instrumentation argument `testRecording=yes`. It grants test permissions, records a short file, checks duration, plays it and deletes it.
