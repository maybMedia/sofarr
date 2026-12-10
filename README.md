# Sofarr

<p align="center">
  <img src=".github/sofarr-hello.gif" alt="Sofarr: Control Sonarr + Radarr from Google TV. Animated green sofa mascot and TV remote." width="960" />
</p>

Control Sonarr + Radarr directly from Google TV. Search for movies and shows, add them to your server, manage your library, and check download progress using your remote.

Built with Kotlin and Jetpack Compose for TV. Works with Chromecast with Google TV and other Android TV devices running Android 8.0 or later.

## Version 0.3

- Top navigation with pill tabs, green branding, and subtle artwork backdrops.
- Continuous horizontal movie/show browsing with two complete rows at the standard TV viewport. There are no catalog pages; use left/right to reach every title.
- Local library search, title/year/recently-added sorting, type/availability/monitoring filters, and genre selection.
- Anchored quality, root-folder, monitoring, sort, and filter menus.
- Select-to-edit fields: focus alone never opens the keyboard. Changes to connections are written only with Save connections.
- Pulsing first-load skeletons, smooth card focus and placement motion, screen transitions, and preloaded crossfading backdrops.
- Three attempts for transient read failures, with 1.5s and 4s delays. Authentication/validation failures and all modifying requests are not retried automatically.
- Library management: monitor/unmonitor titles, search movie releases, browse seasons/episodes, monitor/search individual episodes, remove episode downloads, inspect/delete files, and remove a title with or without its files.
- Radarr and Sonarr settings side by side on one screen, with stationary status and save controls.
- Readable download estimates, such as `42d 38m left` instead of raw TimeSpan strings.
- In-place updates preserve the existing app ID, signing key, encrypted preference keys, and Android Keystore alias.

### Core features

- Independent Radarr and Sonarr connections: configure either service or both.
- Search both services by title, with movie/show filters and existing-library detection.
- Browse libraries, posters, overviews, and movie/episode availability.
- Add movies and series with your server's quality profiles and root folders.
- Choose series monitoring (all, future, missing, or none) and whether to search immediately.
- View paginated download queues, progress, time remaining, and server warnings.
- D-pad navigation, visible focus states, a TV launcher entry, and masked API key fields.
- API keys encrypted using Android Keystore; app backups disabled.
- Supports HTTP LAN servers, trusted HTTPS endpoints, and reverse proxy base paths.

This is a personal server client. Requests go directly from your TV to Radarr/Sonarr, using the permissions of their API keys. The app does not require a Jellyseerr server or a TMDB API key. Adding a title sends a real request to your server and can start downloads.

The app uses title search rather than a trending/recommendation catalog. Playback, approval workflows, multiple users, renaming/importing files, and download-client management are outside the current version. Download status updates with the Refresh button.

### Manage media

Open a title already in your library, then select **Manage library / episodes / files**. Sonarr titles include a season selector and episode actions. **Add / search for episode** enables monitoring and asks Sonarr to search; **Remove download & unmonitor** disables monitoring and deletes its downloaded file. Episode metadata remains in Sonarr. A shared episode file can contain multiple episodes.

The Files view shows the server path, quality, and size. File deletion requires confirmation and leaves the title in the library; monitored files may be downloaded again. Removing a title defaults to **keeping files on disk**. Deleting those files as well requires a separate explicit choice. Multi-step server operations are not atomic: if a request times out, refresh before retrying.

## Build

1. Open this directory in Android Studio.
2. Install Android SDK Platform 35 and Build Tools 35.0.0 through SDK Manager.
3. Use JDK 17 or 21 for Gradle. Android Studio's bundled JDK is suitable.
4. Let Android Studio create `local.properties` with your SDK path. Alternatively, set `ANDROID_HOME` to your SDK installation.
5. Run:

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

On macOS/Linux use `./gradlew` (run `chmod +x gradlew` first if needed).

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Debug builds are for personal testing; configure a release signing key before distribution.

The personal TV APK uses R8 and a non-debuggable runtime for rendering performance, even though its Gradle variant is named `debug`. Android Studio's Run action works; attaching a debugger requires temporarily enabling `isDebuggable`. Keep `app/build/outputs/mapping/debug/mapping.txt` alongside the APK when diagnosing crash reports. The application uses Compose 1.8's documented legacy rectangle-tracking path after device profiling identified bounds bookkeeping as a scrolling hotspot; review this fallback when upgrading the pinned Compose dependency.

This variant includes a shell-invoked, read-only update check: `adb shell am instrument -w dev.sofarr.tv/.preview.SettingsCheckInstrumentation`. It returns only `settingsSha256`, never credential values, and does not write settings. This lets an updater verify retention without making the distributed app debuggable. The sample activity and validation instrumentation are excluded from release builds.

When updating an existing installation, use `adb install -r` with the same signing key. Keep the application ID `dev.sofarr.tv`, preference file `servers`, and Keystore alias `sofarr.server.keys` stable. Do not uninstall the app or clear its storage during an update; those actions erase saved settings.

Build versions are pinned in the Gradle files. The project includes its Gradle wrapper. Local SDK tools and build artifacts are ignored by Git.

## App artwork

The TV launcher uses a rounded mint-and-ivory sofa on a deep green tile. The same icon appears in the top navigation and in the **Sofarr** TV banner. These are native Android vector resources referenced by the app manifest.

The app's icon and banner are maintained directly in `app/src/main/res/drawable/ic_launcher.xml` and `app/src/main/res/drawable/tv_banner.xml`.

## Preview on desktop

### Screen previews in Android Studio

1. Open this project in Android Studio and let Gradle sync. Use an Android Studio version compatible with Android Gradle Plugin 8.10.
2. Select the **debug** build variant.
3. Open `app/src/debug/java/dev/sofarr/tv/preview/PreviewActivity.kt`.
4. Select **Split** or **Design** in the editor and click **Build & Refresh** if prompted.

The Preview panel contains Library, Search, Downloads, and Settings at a 960 × 540 dp TV viewport. It renders the same Compose screens used by the installed app, with fictional sample titles and placeholder poster cards. No API keys or running servers are needed. For complete focus, keyboard, and remote navigation testing, use an emulator.

### Run the app in a TV emulator

1. In Android Studio's **Device Manager**, create a virtual device using a **TV** hardware profile and an available Android TV / Google TV system image, API 26 or newer. Android Studio will download the emulator and system image if needed.
2. Start the virtual TV and run the **app** configuration. This runs the actual app, where you can enter your server settings.
3. To use sample data instead, install the debug APK and launch its dedicated demo activity:

```powershell
adb -e install -r app/build/outputs/apk/debug/app-debug.apk
adb -e shell am start -n dev.sofarr.tv/.preview.PreviewActivity
```

The demo is marked **PREVIEW · SAMPLE DATA**. You can navigate screens, search the sample catalog, open titles, and try adding **After the Rain** or **Signal Lost**. Changes stay in memory; saving settings, testing connections, and adding titles do not contact servers or persist credentials. The demo activity and Compose tooling are excluded from release builds.

Use the emulator's D-pad controls and Back button to test remote navigation. This project does not currently have a browser-based version of the app. Android Studio previews and the TV emulator run on your desktop.

## Install on Chromecast with Google TV

1. Enable developer options on the TV by selecting the OS build entry repeatedly under Settings → System → About.
2. Enable USB/network debugging in developer options, as available on your device.
3. On your computer, connect ADB to the TV's IP address. Accept the debugging authorization on the TV:

```powershell
adb connect 192.168.1.50:5555
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

If your TV exposes wireless pairing, use its displayed pairing address and port with `adb pair`, then its debugging address with `adb connect`. Debugging menu labels and ports vary by TV firmware. The app appears in the TV app launcher as **Sofarr**.

## Connect your servers

Open Sofarr's Settings and enter the base URL and API key for each service:

| Service | Example base URL |
| --- | --- |
| Radarr | `http://192.168.1.100:7878` |
| Sonarr | `http://192.168.1.100:8989` |
| Reverse proxy | `https://media.example.com/radarr` |

Find each API key in that service's **Settings → General → Security**. Select **Test**, then **Save settings**. Leave both fields blank to disconnect a service. The service indicators show saved configuration; Test checks connectivity.

Use an address reachable from the TV. `localhost` refers to the TV, and Docker service names usually cannot be resolved by it. Do not append `/api/v3`. Set up quality profiles, root folders, indexers, and download clients on Radarr/Sonarr first.

HTTP support is enabled for home LAN servers. For remote access, use HTTPS with a certificate trusted by Android, or a VPN; API keys travel unencrypted over HTTP. Redirects are rejected to prevent forwarding API keys, so enter a reverse proxy's final URL. Authentication portals or proxies requiring additional credentials are not supported.

## Remote controls

- **D-pad:** move between navigation, inputs, cards, and actions.
- **Select:** open a title, activate a button, or edit a field with the TV keyboard.
- **Back:** close a title or return to the library. Back from the library exits normally.
- **Left / right on cards:** scroll continuously through the full catalog. Up/down switches rows and reaches the navigation and controls.
- **Text fields:** focus highlights the field; Select opens an editor. Apply accepts the text; Back/Cancel discards it. Library searches filter locally, while Search queries the servers.
- **Quality / folder / monitoring selectors:** Select opens a dropdown; choose an option with the remote.
- Voice entry depends on the installed TV keyboard's microphone support.

Search results show whether a title already exists locally. Adding is explicit, and existing titles have no add action. If an add request times out, refresh your library before retrying: the server may have completed the request.

## Project structure

```text
app/src/main/java/dev/sofarr/tv/
  MainActivity.kt          Android entry point
  AppViewModel.kt          Screen state and operations
  data/ArrClient.kt        API v3 transport and endpoint calls
  data/ArrModels.kt        Models and add-title payloads
  data/SettingsStore.kt    Local storage and Keystore encryption
  ui/SofarrApp.kt         TV screens and focusable controls
app/src/test/              Mock-server API and payload tests
```

The 28 unit tests cover URL encoding, reverse proxy paths, API key headers, add payloads, duplicate rejection, authentication/redirect handling, bounded retries, file/episode/removal requests, library search/filter/sort combinations, download estimates, and row sizing across TV viewport sizes and font scales. Destructive API tests use a local mock server. TV checks use the debug-only sample-data activity for management controls; they do not delete actual media. Updates use the existing signing key, and the encrypted settings file's checksum is verified before and after installation.

## API and platform references

- [Compose for TV](https://developer.android.com/training/tv/playback/compose)
- [Create and run a TV app](https://developer.android.com/training/tv/get-started/create)
- [Radarr API v3](https://radarr.video/docs/api/)
- [Sonarr API v3](https://sonarr.tv/docs/api/)
- [ADB connection and installation](https://developer.android.com/tools/adb)

Sofarr is an independent project and is not affiliated with Google, Radarr, Sonarr, or Jellyseerr.
