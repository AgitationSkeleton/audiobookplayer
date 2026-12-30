# Folio

An Android 8+ audiobook player with a glass finish, a folder-based shelf and local English captions.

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
