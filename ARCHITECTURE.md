# Repost-tiktok — Initial Architecture & MVP Plan

## Current repository state
At the time of this document, the repository contains a minimal README and the agent specification. No Android project structure or Gradle build files were found. Treat this as a greenfield Android project unless later commits add code.

## Product goal
A native Android utility that lets a user quickly prepare a video they own or are authorized to reuse, add preset hashtags, preview it, and hand it off to TikTok for publication. The app must not rely on unofficial scraping, hidden TikTok endpoints, password collection, or silent posting.

## Recommended stack
- Kotlin
- Jetpack Compose + Material 3
- Single-activity app with Navigation Compose (or simple Compose navigation for the MVP)
- MVVM / unidirectional UI state
- Kotlin Coroutines + Flow
- Android DataStore Preferences for hashtags and user preferences
- Android Photo Picker / Storage Access Framework for user-selected media
- Android Sharesheet / supported TikTok share handoff for publishing fallback
- WorkManager only if a real resumable background task is required
- Avoid adding a backend until official API/OAuth requirements make one necessary

## Proposed structure
```
app/
  src/main/
    AndroidManifest.xml
    java/<package>/
      MainActivity.kt
      app/
        App.kt
        navigation/
        theme/
      feature/
        home/
          HomeScreen.kt
          HomeViewModel.kt
          HomeUiState.kt
        importvideo/
          ImportVideoScreen.kt
          ImportVideoViewModel.kt
        preview/
          PreviewScreen.kt
          PreviewViewModel.kt
        settings/
          SettingsScreen.kt
          SettingsViewModel.kt
      core/
        model/
          VideoDraft.kt
          AppSettings.kt
          PublishResult.kt
        media/
          VideoMetadataReader.kt
          MediaImportRepository.kt
        caption/
          CaptionComposer.kt
        publishing/
          TikTokSharePublisher.kt
        storage/
          SettingsRepository.kt
        validation/
          TikTokUrlValidator.kt
    res/
  build.gradle.kts
build.gradle.kts
settings.gradle.kts
gradle/
README.md
AGENT.md
ARCHITECTURE.md
```

Adjust the package name after checking the project owner’s preference; do not hardcode a guessed application ID into release configuration.

## MVP milestones

### Milestone 1 — Buildable app shell
- Create a valid Android Studio/Gradle Kotlin project.
- Compose Material 3 home screen, navigation, app theme, and basic settings route.
- Build successfully on a current stable Android SDK.
- Add README with exact setup and build instructions.

### Milestone 2 — User-owned media import
- Use Photo Picker or SAF to select a local video.
- Read duration, dimensions, file size, and MIME type safely.
- Show a preview and selected-file summary.
- Handle cancellation, unsupported media, and permission errors.
- Do not copy or re-encode the file unless needed.

### Milestone 3 — Caption and hashtag presets
- Settings UI for editable default hashtags.
- Persist settings with DataStore.
- Caption editor prefills the saved hashtags, but allows editing/removing them per post.
- Add caption length counter and basic validation.

### Milestone 4 — TikTok handoff
- Prepare a share/export action using Android's supported share flow and documented TikTok capabilities.
- User reviews the video/caption and completes publication inside TikTok if direct official API posting is not available.
- Show honest states: ready, handed off, user action needed, failed.
- Do not mark a post published unless an approved integration confirms it.

### Milestone 5 — Floating bubble (separate feature)
- Investigate current Android overlay permission, foreground-service, notification, and Play policy requirements before implementing.
- Make the bubble opt-in, draggable, dismissible, and non-obstructive.
- Bubble opens a small panel with a URL input and a route to local video import.
- If overlay is unsuitable for distribution, offer a notification/quick tile/shortcut alternative.
- URL support must use authorized sources only; a pasted URL alone is not permission to download or repost a creator's video.

## Core domain models (initial contracts)
- `VideoDraft`: source URI, display name, MIME type, duration, dimensions, optional caption, local import status.
- `AppSettings`: hashtag preset, optional caption prefix, user preferences.
- `PublishResult`: outcome enum, message, optional destination URI; never fabricate success.

Keep UI independent from media-source and publishing implementations using interfaces, so future approved providers can be plugged in without rewriting screens.

## Quality and safety gates
- Validate schemes, hosts, redirects, file types, sizes, and metadata before processing external input.
- Do not store TikTok credentials or OAuth secrets in the Android client.
- Use official TikTok API docs and approvals before implementing direct API posting.
- Preserve creator attribution and watermarks unless the user owns the content or has explicit editing rights.
- Require explicit user confirmation before any post action.
- Never log tokens, private URLs, or media content.

## Definition of MVP done
- Project builds from a clean checkout.
- User can select a local video, preview it, edit caption, apply/edit hashtag presets, and open a supported TikTok handoff.
- Settings persist across restarts.
- Errors and platform limitations are clearly presented.
- README includes build steps, permission explanations, and known limitations.
- Tests cover hashtag composition, URL validation, and settings behavior where implemented.
