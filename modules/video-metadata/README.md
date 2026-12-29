# Local video metadata reader

Android/Kotlin helper for inspecting a user-selected local video URI. It reads display name, MIME type, file size, duration, encoded dimensions, rotation and display-adjusted dimensions.

## Scope
- Uses Android ContentResolver and MediaMetadataRetriever.
- Runs I/O work on Dispatchers.IO.
- Accepts content:// and file:// URIs only.
- Returns structured errors; does not expose stack traces to UI.
- Always releases MediaMetadataRetriever.
- Does not download, transcode, strip watermark, or upload media.

## Integration
Copy the source into the consolidated app's Kotlin source tree and add kotlinx-coroutines-android if not already present. Caller should obtain URI through Android Photo Picker or SAF and retain read access as needed.

## Important
Metadata and MIME types are informational, not a complete security/content validation. Before processing, also enforce product file-size and duration limits, validate supported formats, and handle malicious/corrupt media defensively. A reported resolution is not proof of visual quality or original source quality.

No Gradle build/test run was possible on this branch because the repository's default branch does not yet contain an Android project scaffold.
