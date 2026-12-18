# Tometo Music · Music sources

## Maintaining the music sources

For the Android preview, read [the adapter guide](online-sources/README.md). The GitHub branch `feature/tometo-music-sources` is the working branch. Keep the same preview application ID and private signing key for updates. Increment versionCode and versionName before shipping an update. Never commit the signing key or API credentials.

Tap the tomato to open keyboard chat. Send “Play” followed by a song title to request playback. Ask for help to check connectivity, playback and permissions. Send uses local commands first, then Gemini for music requests. Use Search → Online for a manual lookup. Voice uses the same key. Playback requests with no local or catalog match may send the query to YouTube and try up to three candidates in the preview. Only confirmed playback counts as success. Diagnostic context and recent chat can be sent to Gemini for assistance. For Identify, the microphone captures up to eight seconds after permission. Tometo sends a derived signature to Shazam. The unofficial interface may be unavailable. This is a preview, and a match or a playable recording is not guaranteed. The adapted Metrolist generator and regression test are GPL-3.0, with upstream attribution and license in app/src/main/assets/third_party/Metrolist.txt. Check license compatibility and provide corresponding source when distributing.

## Layout and controls in 1.7

- Library → History lists each available song once, most recent first. It is independent of the Home language filter and the 20-item recent mix. YouTube listens are recorded by the playback service once audio starts, including while the app screen is closed. Private listening hides the list and skips new plays. Replaying YouTube needs an internet connection. Only metadata and the stable track ID are saved.

- Search is a full-screen tab. Library searches local files. Online handles catalog and provider results. Tometo offers keyboard commands and a voice shortcut after key setup. Tap Identify Music in the home header, either search field or the AI header. Android may ask for microphone permission.
- The main player opens from the Home mini-player. Tap or drag the waveform to seek. Use the top menu for cover art, queue, playlists and audio tools. EQ is shown when supported. Theme choices are in Settings.
- The player has no separate lyrics service. External search appears for usable input. Provider availability, app installation, Android permissions and connectivity govern live actions.

## Trying the preview

The optional preview build is installed as **Tometo Music** with its own Android application ID and storage. It leaves the AI Studio installation in place. The debug APK is for private testing.

1. Tap Search → Online. Try Bengali, Hindi or Telugu. Pick a recording to stream it in Tometo. Open Source and the license links for credits. The eight launch recordings are a small selection from GeetGanga and Wikimedia Commons. No files are bundled from those sites.
2. Type a song or paste a supported link. Spotify and YouTube Music open their own apps or fall back to their websites. Playback is managed by the chosen service. Sharing from either app to Tometo also works for supported links. Original tracking parameters are removed.
3. To use [NewPipe](https://github.com/TeamNewPipe/NewPipe) as an optional external player, install the official app separately. Expand Search in another app and choose NewPipe when Android offers a compatible handler. NewPipe receives a plain-text Android share, then offers its own actions, including Background where supported. Its availability, settings and applicable service terms still apply.
4. In My Files, grant access with Scan music. Subsequent scans run on resume or after media changes while the app is active. The filter checks MediaStore flags, folders and file names. It cannot recognize every mislabelled recording. Use Import Audio Files to pick excluded audio manually.
5. Tap the Daily Mix tomato for chat and voice controls. Drag it to move it. Online selections and local music have separate default queues. If a stream fails, retry or switch to My Files. Use Search to pick a specific version.

## Liquid Glass preview 1.6

- Home shows a daily mix, filters for available languages and a mini-player. Current audio is excluded from recent and personal shelves. Made for you uses scanned music. Trending uses play counts for scanned tracks. Empty shelves disappear. The licensed launch catalog is limited. It does not represent Spotify's library or live charts. When offline, discovery prioritizes scanned phone music.
- No music files are packaged in the APK. Songs from the open catalog stream from their original servers.
- Settings offers Midnight tide (cyan), Mint garden (sage green) and follow-system themes. The floating glass dock uses backdrop blur on supported hardware; older devices use a legible translucent surface.
- Tometo dances through a 60-second loop while audio plays. Playback position, speed, and broad genre influence its movement. It rests on pause and eventually sleeps. It does not perform live beat detection.
- Under Settings, Gemini API key configures both voice and AI search. Keys are encrypted using Android Keystore and never included in backup. Live and text models are selected from the API model list. Gemini quota and model access apply.
- Guest users can export or import a local JSON backup of their likes, lists and recent history. Track references are matched to music available on the destination phone. Audio and provider credentials are excluded. The optional private listening mode disables new history entries. Cloud accounts and sync are pending.

## Experimental in-app YouTube audio

The debug variant includes [NewPipeExtractor v0.27.1](https://github.com/TeamNewPipe/NewPipeExtractor/tree/v0.27.1) as a direct dependency. Release builds omit the extractor and keep the external app buttons.

1. Open **Search → Online** and type a name. Tap **Search YouTube** to submit the search, then tap one result. Alternatively, paste or share a single YouTube video URL and tap **Play YouTube audio**. Merely typing a name or sharing a link makes no request to this provider.
2. Tometo requests public metadata and selects an original progressive audio stream when available. Media3 plays it in the existing service. No separate app or account key is required for the experiment. Playlists and live streams are outside its scope. Login requirements, region restrictions or upstream changes can prevent playback.
3. The library stores only track metadata and a stable ID. The app holds a small number of temporary audio URLs in process memory for reuse for up to ten minutes. On playback error, tap Play to retry with a fresh URL. Alternatively use YouTube Music or the external NewPipe app. There is no offline audio download feature.

This is an unofficial client. Review the [YouTube terms](https://www.youtube.com/static?template=terms) and [API policies](https://developers.google.com/youtube/terms/developer-policies) before use. The official API restricts separate audio and background playback. Use only where authorized. Access to a public link does not grant permission to redistribute content.

Team NewPipe distributes NewPipeExtractor under GPL-3.0-or-later. Its license is included in the debug assets under third_party. The audio transport follows the [NewPipe progressive player protocol](https://github.com/TeamNewPipe/NewPipe/blob/dev/app/src/main/java/org/schabi/newpipe/player/datasource/YoutubeHttpDataSource.java). The debug APK is for private evaluation. Before sharing a combined build, check all dependency licenses and distribution rights, and meet applicable GPL and corresponding-source obligations. This change does not relicense the existing app.

## What runs locally

Favorites and recent listening influence artist, album and genre or language matching. The Kotlin implementation adapts the angular distance calculation from [Spotify Annoy](https://github.com/spotify/annoy/blob/379f744667aba6b40ba3db8a07678df173a88f74/src/annoylib.h) under Apache 2.0. A copy of the license and changes is in app/src/main/assets/third_party/annoy.txt. This is a small exact ranking pass. It does not run the Annoy tree index or Spotify's production recommender.

External destinations receive the chosen name or URL on tap. A selected in-app track connects to its source server. Tometo voice connects directly to the Gemini Live API using the user’s own Google AI Studio key. Device, imported and YouTube listings are excluded from its automatic summary. No Spotify credentials or third-party APKs are bundled. Account-based streaming is subject to the provider's subscription and availability. Recheck catalog permissions and hosting before wider distribution.

## Building a separate test APK

Use JDK 21 and Android SDK 36.1. AI Studio normally provides the project debug keystore. For a clean checkout without debug.keystore, create your own local Android debug key once. Keep keys private and never commit them.

```sh
test -f debug.keystore || keytool -genkeypair -keystore debug.keystore -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 9000 -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=IN"
./gradlew -PtometoPreview=true :app:assembleDebug :app:testDebugUnitTest
```

The preview is written to app/build/outputs/apk/debug/app-debug.apk. Omit the preview property for the existing application ID. Use the same signing key to update the same installation. Test playback, phone locking, incoming calls and external player handoff on an Android phone before distributing.
