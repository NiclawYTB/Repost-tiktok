# Local video import policy

Pure JVM policy that checks metadata from a user-selected local video before the app proceeds to preview/share.

## Default limits
- MIME allowlist: MP4, QuickTime/MOV, WebM, 3GPP/3GPP2, Matroska, MPEG
- Maximum file size: 1 GiB
- Maximum duration: 10 minutes
- Width and height must be known and positive
- Unknown MIME or size is rejected rather than silently bypassing checks

Limits can be customized by injecting a policy instance. MIME values are normalized to lowercase and parameters after `; ` are ignored.

## Integration
Add `:media-policy` to settings.gradle.kts and depend on it from app. After the local URI is read with Android MediaMetadataRetriever / ContentResolver, map metadata to `LocalVideoFacts` and show a friendly UI message for each `Reason` before preview/share.

This is not a security scanner and does not prove codec validity, ownership, or permission to repost. Keep using Android Photo Picker/SAF and catch decode/permission errors. The policy does not access the network, mutate media, download TikTok content, or strip watermarks.

## Tests
JUnit tests cover accepted media, exact limit boundaries, unknown/unsupported MIME, size and duration failures, invalid dimensions, and custom limits. They require a JVM Gradle test task.
