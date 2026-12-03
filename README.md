# MovieBox Android

A native Android client for the MovieBox-TUI engine. The interface is deliberately a polished mobile flow rather than a terminal-style UI.

## Playback setup flow

1. Search and select a movie or series.
2. Choose an available audio language / dub (uses the upstream `dubs[].subject_id` when provided).
3. Choose a release / quality preset returned by the provider.
4. Choose subtitles: no subtitles, or load a local `.srt`, `.vtt`, `.ass` or `.ssa` file.
5. Choose MovieBox's built-in Media3 player or hand the stream to VLC / another installed player.

Series also allow season and episode selection on the quality step.

## Included

- Native Kotlin + Jetpack Compose interface with dark violet / teal styling.
- Search, title details, audio-language selection and release discovery through the MovieBox web API.
- Built-in AndroidX Media3 / ExoPlayer playback.
- Embedded audio, video and subtitle track selection when supplied by the media stream.
- External subtitle file attachment in the built-in player.
- Android `ACTION_VIEW` hand-off for VLC and other compatible apps.
- Basic Android DownloadManager integration.

## Build in GitHub Codespaces

1. Open this folder in a Codespace.
2. Install JDK 17 and Android SDK platform 35 + build-tools 35.0.0.
3. Run `gradle :app:assembleDebug` (or generate a Gradle wrapper first with `gradle wrapper`).
4. APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Integration notes / limitations

- API base is `https://moviebox-tui-web-chi.vercel.app` in `MovieBoxApi.kt`.
- Audio language choices use upstream `dubs` metadata and select the matching `subject_id` for release discovery. If a provider returns no dub metadata, the app shows an Original option.
- Quality presets are the actual releases returned by the provider; the app does not invent unavailable resolutions.
- Subtitle selection currently supports local subtitle files and embedded subtitle tracks in the player. Online subtitle discovery needs a dedicated engine endpoint; the current web API does not expose the TUI subtitle picker yet.
- The DownloadManager button is a basic direct stream download. It does not yet reuse the upstream multi-segment downloader, pause/resume state files, or provider-specific download headers.
- VLC hand-off passes the stream proxy URL. Validate redirects and provider-specific headers on a physical device; some external players may not preserve all request behavior.
- This source update has not been compiled into an APK in this environment because Gradle / Android SDK are not installed here.

## Upstream projects

- Engine: https://github.com/mesamirh/MovieBox-Tui
- Web API: https://github.com/tanees-ahmad-10/MovieBox-Tui-Web

Keep applicable upstream MIT / Apache-2.0 notices when redistributing derived work.
