# Tometo Player · Music sources

## Trying the preview

The optional preview build is installed as **Tometo Preview** with its own Android application ID and storage. It leaves the AI Studio installation in place. The debug APK is for private testing.

1. Tap Search → Online. Try বাংলা, Hindi or Telugu. Pick an entry under **Play here** to stream it in Tometo. Open Source and the license links for credits. The eight launch recordings are a small selection from GeetGanga and Wikimedia Commons. No files are bundled from those sites.
2. Type a song or paste a supported link. Spotify and YouTube Music open their own apps or fall back to their websites. Playback is managed by the chosen service. Sharing from either app to Tometo also works for supported links. Original tracking parameters are removed.
3. To use [NewPipe](https://github.com/TeamNewPipe/NewPipe) as an optional external player, install the official app separately. Choose Open in NewPipe. NewPipe receives a plain-text Android share, then offers its own actions, including Background where supported. Its availability, settings and applicable service terms still apply. Tometo never extracts or downloads audio from YouTube.
4. In Library, grant access with Scan Device Audio, then tap My Files. Subsequent scans run on resume or after media changes while the app is active. The filter checks MediaStore flags, folders and file names. It cannot recognize every mislabelled recording. Use Import Audio Files to pick excluded audio manually.
5. Tap the tomato to play a related track. Online selections and local music have separate default queues. If a stream fails, retry or switch to My Files. Automatic guessing on a failed voice query is disabled.

## What runs locally

Favorites and recent listening influence artist, album and genre or language matching. The Kotlin implementation adapts the angular distance calculation from [Spotify Annoy](https://github.com/spotify/annoy/blob/379f744667aba6b40ba3db8a07678df173a88f74/src/annoylib.h) under Apache 2.0. A copy of the license and changes is in app/src/main/assets/third_party/annoy.txt. This is a small exact ranking pass. It does not run the Annoy tree index or Spotify's production recommender.

External destinations receive the chosen name or URL on tap. A selected in-app track connects to its source server. The existing voice feature uses Firebase. Device and imported listings are excluded from its automatic summary. No Spotify credentials, third-party APKs or NewPipe source are bundled. Account-based streaming is subject to the provider's subscription and availability. Recheck catalog permissions and hosting before wider distribution.

## Building a separate test APK

Use JDK 21 and Android SDK 36.1. AI Studio normally provides the project debug keystore. For a clean checkout without debug.keystore, create your own local Android debug key once. Keep keys private and never commit them.

```sh
test -f debug.keystore || keytool -genkeypair -keystore debug.keystore -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 9000 -storepass android -keypass android -dname "CN=Android Debug,O=Android,C=IN"
./gradlew -PtometoPreview=true :app:assembleDebug :app:testDebugUnitTest
```

The preview is written to app/build/outputs/apk/debug/app-debug.apk. Omit the preview property for the existing application ID. Use the same signing key to update the same installation. Test playback, phone locking, incoming calls and external player handoff on an Android phone before distributing.
