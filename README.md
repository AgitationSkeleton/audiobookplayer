# Folio

An Android 8+ audiobook player with a glass finish, a folder-based shelf and local English captions.

[Download the latest signed APK](https://github.com/AgitationSkeleton/audiobookplayer/releases/latest) | [Android builds](https://github.com/AgitationSkeleton/audiobookplayer/actions/workflows/android.yml)

## Screenshots

Explore the Library, Player and Settings in all five glass finishes. Evergreen in dark mode is the default. Select a screenshot to see it at full size.

These previews use Folio's Android views rendered with Robolectric on Android 14, with sample books and playback progress.

<details open>
<summary><strong>Evergreen</strong> / Dark and light</summary>

| Library | Player | Settings |
| --- | --- | --- |
| [![Library in Evergreen dark mode](docs/screenshots/evergreen-dark-library.png)](docs/screenshots/evergreen-dark-library.png) | [![Player in Evergreen dark mode](docs/screenshots/evergreen-dark-player.png)](docs/screenshots/evergreen-dark-player.png) | [![Settings in Evergreen dark mode](docs/screenshots/evergreen-dark-settings.png)](docs/screenshots/evergreen-dark-settings.png) |
| [![Library in Evergreen light mode](docs/screenshots/evergreen-light-library.png)](docs/screenshots/evergreen-light-library.png) | [![Player in Evergreen light mode](docs/screenshots/evergreen-light-player.png)](docs/screenshots/evergreen-light-player.png) | [![Settings in Evergreen light mode](docs/screenshots/evergreen-light-settings.png)](docs/screenshots/evergreen-light-settings.png) |

</details>

<details>
<summary><strong>Aero blue</strong> / Dark and light</summary>

| Library | Player | Settings |
| --- | --- | --- |
| [![Library in Aero blue dark mode](docs/screenshots/aero-blue-dark-library.png)](docs/screenshots/aero-blue-dark-library.png) | [![Player in Aero blue dark mode](docs/screenshots/aero-blue-dark-player.png)](docs/screenshots/aero-blue-dark-player.png) | [![Settings in Aero blue dark mode](docs/screenshots/aero-blue-dark-settings.png)](docs/screenshots/aero-blue-dark-settings.png) |
| [![Library in Aero blue light mode](docs/screenshots/aero-blue-light-library.png)](docs/screenshots/aero-blue-light-library.png) | [![Player in Aero blue light mode](docs/screenshots/aero-blue-light-player.png)](docs/screenshots/aero-blue-light-player.png) | [![Settings in Aero blue light mode](docs/screenshots/aero-blue-light-settings.png)](docs/screenshots/aero-blue-light-settings.png) |

</details>

<details>
<summary><strong>Amethyst</strong> / Dark and light</summary>

| Library | Player | Settings |
| --- | --- | --- |
| [![Library in Amethyst dark mode](docs/screenshots/amethyst-dark-library.png)](docs/screenshots/amethyst-dark-library.png) | [![Player in Amethyst dark mode](docs/screenshots/amethyst-dark-player.png)](docs/screenshots/amethyst-dark-player.png) | [![Settings in Amethyst dark mode](docs/screenshots/amethyst-dark-settings.png)](docs/screenshots/amethyst-dark-settings.png) |
| [![Library in Amethyst light mode](docs/screenshots/amethyst-light-library.png)](docs/screenshots/amethyst-light-library.png) | [![Player in Amethyst light mode](docs/screenshots/amethyst-light-player.png)](docs/screenshots/amethyst-light-player.png) | [![Settings in Amethyst light mode](docs/screenshots/amethyst-light-settings.png)](docs/screenshots/amethyst-light-settings.png) |

</details>

<details>
<summary><strong>Amber</strong> / Dark and light</summary>

| Library | Player | Settings |
| --- | --- | --- |
| [![Library in Amber dark mode](docs/screenshots/amber-dark-library.png)](docs/screenshots/amber-dark-library.png) | [![Player in Amber dark mode](docs/screenshots/amber-dark-player.png)](docs/screenshots/amber-dark-player.png) | [![Settings in Amber dark mode](docs/screenshots/amber-dark-settings.png)](docs/screenshots/amber-dark-settings.png) |
| [![Library in Amber light mode](docs/screenshots/amber-light-library.png)](docs/screenshots/amber-light-library.png) | [![Player in Amber light mode](docs/screenshots/amber-light-player.png)](docs/screenshots/amber-light-player.png) | [![Settings in Amber light mode](docs/screenshots/amber-light-settings.png)](docs/screenshots/amber-light-settings.png) |

</details>

<details>
<summary><strong>Graphite</strong> / Dark and light</summary>

| Library | Player | Settings |
| --- | --- | --- |
| [![Library in Graphite dark mode](docs/screenshots/graphite-dark-library.png)](docs/screenshots/graphite-dark-library.png) | [![Player in Graphite dark mode](docs/screenshots/graphite-dark-player.png)](docs/screenshots/graphite-dark-player.png) | [![Settings in Graphite dark mode](docs/screenshots/graphite-dark-settings.png)](docs/screenshots/graphite-dark-settings.png) |
| [![Library in Graphite light mode](docs/screenshots/graphite-light-library.png)](docs/screenshots/graphite-light-library.png) | [![Player in Graphite light mode](docs/screenshots/graphite-light-player.png)](docs/screenshots/graphite-light-player.png) | [![Settings in Graphite light mode](docs/screenshots/graphite-light-settings.png)](docs/screenshots/graphite-light-settings.png) |

</details>

## Listening

1. Copy your books to the phone. Put one book per folder and one chapter per audio file. Select the parent folder in Library. Tap Refresh after adding files.
2. Tap a book and press Play. Grant Phone access to pause on incoming and active cellular calls. Press Play to continue after a call.
3. Drag the timeline and confirm the destination. Undo seek remembers up to twelve previous positions per book, including chapter changes and short jumps.
4. Open Settings for light mode, five glass finishes, individual controls, confirmation preferences, book volume and continuous playback.

Tracks use natural filename order. Auto books is opt-in and follows numbered sibling folders with the same prefix, for example Series 02 - Title, Series 02.1 - Story, Series 03 - Title. Embedded chapter markers in single files are not indexed. Resume positions are saved every three seconds and on pause.

## Audio and privacy

Mix with other apps is on by default. Folio plays speech without requesting exclusive control of audio focus in this mode. Its volume slider scales the book within Android's shared media volume. Android, Bluetooth devices and other apps can still change routing, mute output or send media commands. Phone permission is optional and used for cellular call state. VoIP calls may behave differently. Enable Pause on disconnect to avoid playing through the speaker after disconnecting headphones.

Folder artwork takes priority. Unless Online covers is disabled, missing artwork is looked up by title and series through Open Library and cached. Matches can be inaccurate. Disable before choosing a folder to avoid those requests.

Captions download the Vosk small US English 0.15 model from alphacephei.com on first use. Recognition runs locally in six-second blocks while the player is open. No audio is uploaded. Accuracy and delay depend on the recording and phone.

## Build

Use JDK 21, Android SDK 36 and the included Gradle wrapper. Set ANDROID_HOME and run `./gradlew assembleDebug lintDebug` or `gradlew.bat assembleDebug lintDebug`. Release builds are unsigned. Keep all signing material outside the checkout.

To check chapter ordering on a numbered series locally, compile `javac -d build src/main/java/app/folio/Book.java LibraryCheck.java` and run `java -cp build app.folio.LibraryCheck "path/to/series"`.

Speech recognition uses [Vosk](https://alphacephei.com/vosk/) and [JNA](https://github.com/java-native-access/jna). Cover data comes from [Open Library](https://openlibrary.org/).

## APK releases

Main branch pushes, pull requests and manual Actions runs build and lint the app. The debug APK is available as a workflow artifact for seven days. Install the signed APK from Releases for normal use.

To publish an update, increment both versionCode and versionName in build.gradle, merge to main and push a matching version tag such as v1.0.3. The workflow checks the APK version, signs on a separate runner, verifies the signing certificate and publishes the APK with its SHA-256 checksum.

The apk-release environment is restricted to version tags. Its FOLIO_KEYSTORE and FOLIO_PASSWORD secrets hold the base64 PKCS12 keystore and its password. Keep a secure backup outside Git.
