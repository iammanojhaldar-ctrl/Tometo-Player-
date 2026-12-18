# Tometo Music source adapters

The Android app packages no songs. Its local MediaStore and document queues work independently of the following services.

| Component | Location relative to app/src |
| --- | --- |
| Preview source switch | debug/java/com/example/sources/ActiveSource.kt |
| Current YouTube adapter | debug/java/com/example/sources/NewPipeAudio.kt |
| Source contract | main/java/com/example/sources/YouTubeAudio.kt |
| Playback transport | main/java/com/example/player/AudioResolver.kt |
| Released build without experimental streaming | release/java/com/example/sources/YouTubeProvider.kt |
| Independent licensed streams | main/java/com/example/sources/OpenCatalog.kt |
| Audio recognition | main/java/com/example/recognition/ |
| Provider tests | testDebug/java/com/example/sources/ |

## Switch or disable

1. To disable the preview integration set the binding in ActiveSource.kt to null. Users still have My Files and the separate open catalog.
2. For another implementation with compatible YouTube IDs, implement YouTubeProvider beside NewPipeAudio. Implement search, resolve and invalidate. Return stable track IDs and resolve temporary streams only in memory. Bind the implementation in ActiveSource.kt. A reviewed alternative HTTPS GET transport must specify its own narrow trusted host policy and set useProgressivePost to false.
3. For a different catalog, use its own source ID namespace. Update the URI resolver, persisted ID mapping, UI labels and attribution. Never reinterpret an old video ID as a track from an unrelated catalog. Review licensing, service terms and dependency versions before adding code. A repository URL alone cannot load a provider.
4. Run ./gradlew -PtometoPreview=true :app:testDebugUnitTest :app:assembleDebug with the private preview signing key. Check search, seek, screen lock, retry after a failure and offline playback on an Android phone. Publish a signed update. No remote code is downloaded by the app.

An error on one song does not establish that the whole provider has closed. On search or playback failure Tometo offers retry or My Files.
