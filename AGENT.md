# AGENT.md — TikTok Link-to-Post Android Assistant

## Mission

Build an Android app that makes it fast to prepare and publish TikTok videos the user owns or has permission to reuse.

Core flow:
1. A persistent floating bubble is available over other Android apps (with explicit user-granted overlay permission).
2. Tapping the bubble opens a compact panel with a field to paste a TikTok video URL.
3. The app validates the URL and retrieves the video only through a permitted/authorized source or a user-provided file. Preserve the best available quality; do not bypass access controls or remove another creator's watermark without permission.
4. The user sees a preview and can edit the caption and preset hashtags.
5. The app hands the video to TikTok using an approved integration or Android share flow. The user must review and explicitly confirm publication.
6. Show clear progress, success/failure states, and a link to the posted video when available.

## Important platform and policy constraints

- Do not scrape TikTok using browser cookies, steal/collect passwords, reverse-engineer private endpoints, bypass rate limits, defeat anti-bot controls, or automate taps inside TikTok to evade its safeguards.
- Do not build an indiscriminate downloader/reposter for other creators' content. The user must own the video or have permission to reuse it.
- Do not silently publish. Show a preview, editable caption/hashtags, target account identity when available, and require explicit user consent before upload/posting.
- Use TikTok's official Content Posting API only after implementing its current requirements and obtaining any required app review/audit and scopes. An unaudited integration may be restricted to private/self-only posts. Check current TikTok developer documentation before implementation.
- If official API access is unavailable or the use case is not approved, use Android's share intent / TikTok's supported upload handoff. Let the user finish and confirm the post in TikTok.
- Never store TikTok passwords or embed a client secret in the Android app. Use OAuth/official account authorization where supported; keep secrets server-side if a backend is required.
- Removing a watermark is only permitted for a user's own video or a video whose rights holder explicitly authorizes that edit. Otherwise preserve attribution/watermark or decline the request.
- Treat all pasted URLs and downloaded files as untrusted input. Validate URL schemes/hosts, file type, size, duration, and metadata. Protect against malicious redirects, SSRF, path traversal, and oversized downloads.

## Product requirements

### Floating bubble
- Android-only feature; request `SYSTEM_ALERT_WINDOW` permission with a clear explanation and an in-app switch.
- Bubble can be dragged, repositioned, hidden, and dismissed.
- Tap opens a small overlay panel; tapping outside or Back closes it.
- Bubble should not obstruct TikTok controls; remember its last position.
- Use a foreground service only where required by current Android versions and explain any notification.
- Respect Android background execution limits and Play Store policies. If overlay behavior is not permitted by distribution channel, provide a notification/quick tile or normal app shortcut alternative.

### Link input and video preparation
- Owner decision (2026-12-29): link import may read the public video page, adapted from Ultimate-Downloader. No account or browser cookies, no internal API, no bot-check or rate-limit bypass. After a link import the app opens TikTok directly, without its own preview; the user reviews and publishes there.
- Input accepts a TikTok URL or short-link URL; resolve redirects safely and display the canonical link.
- Validate that the final URL belongs to an approved TikTok domain. Reject unrelated schemes, local-network destinations, and suspicious redirects.
- Show a useful error when the link is private, unavailable, region-restricted, deleted, or cannot be accessed legally.
- Provide alternative actions: select a video from device storage, import a file, or use an authorized source.
- Preserve the original file quality; do not re-encode unless necessary. If conversion is needed, offer a quality setting and explain any loss.
- Show download/import progress, cancellation, retry, and storage destination.
- Never promise “maximum quality” if the source itself is lower quality or the platform does not provide an authorized source.

### Preview and caption settings
- Preview video, duration, resolution, and file size before posting.
- Settings screen contains:
  - Default hashtags (editable list).
  - Default caption/prefix (optional).
  - Hashtag insertion mode: append to caption or separate editable section.
  - Default privacy, only when supported by the official posting method.
  - Save settings locally; never store account passwords.
- Hashtags must be editable for every post. Do not force hidden or misleading tags.
- Provide a caption character counter and validation based on current platform limits.

### Account connection and posting
- Use official TikTok OAuth/API flows only when the app is eligible and approved.
- Display the connected creator/account name before posting if official creator-info data is available.
- Follow current creator-info, privacy, duration, upload, publish-status, API quota requirements.
- The user must tap a clear “Publish” / “Continue to TikTok” button after reviewing the preview and caption.
- If API posting is unavailable, export/share the prepared video and caption to TikTok via a supported Android intent or user-guided flow.
- Never claim the post succeeded until TikTok confirms it. Display statuses such as `Preparing`, `Uploading`, `Processing`, `Published`, `Needs action`, and `Failed`.
- Handle expired authorization, permission revocation, network loss, retry, and rate-limit errors safely.

## Suggested technical architecture

Choose the stack after checking the existing repository. If starting from scratch, prefer:
- Kotlin + Jetpack Compose for native Android UI.
- Android overlay service/window implementation for the bubble.
- ViewModel + Kotlin Coroutines/Flow for state and async work.
- Room or DataStore for local settings and post history.
- WorkManager for resumable/retryable background tasks where appropriate.
- A small secure backend only if official OAuth/API requirements demand server-side secrets or upload orchestration.
- Modular interfaces so the authorized video source and posting provider can be replaced without rewriting UI.

Suggested modules:
- `overlay`: floating bubble, overlay panel, permissions, positioning.
- `link`: URL parsing, validation, safe redirect handling.
- `media`: authorized import/download, metadata, preview, file management.
- `caption`: caption editor, hashtag presets, validation.
- `account`: official authorization state and creator info.
- `publisher`: official API provider and user-guided TikTok share fallback.
- `settings`: hashtag and workflow preferences.
- `history`: local task/post statuses and errors.
- `security`: input validation, secure storage, logging redaction.

Define interfaces such as:
- `VideoSource.resolve(url): VideoSourceResult`
- `MediaImporter.import(uri): MediaFile`
- `Publisher.getAccountInfo(): AccountInfo`
- `Publisher.publish(media, caption, privacy): PublishResult`
- `SettingsRepository.getSettings()/saveSettings()`

These are design contracts, not permission to implement unofficial TikTok endpoints.

## UX states and error handling

Every action must have a visible state:
- Idle / waiting for link
- URL validation
- Source unavailable or permission required
- Import/download in progress
- Ready for preview
- Preparing upload
- Uploading / processing
- Published / user action required / failed

Errors should be understandable and actionable. Never display fake progress or success. Include cancel, retry, and cleanup of temporary files.

## Privacy and security
- Ask only for necessary Android permissions and explain them.
- Keep media on-device by default; clearly disclose any server upload.
- Use HTTPS and official authorization.
- Do not log access tokens, passwords, private URLs, or video contents.
- Allow users to disconnect their account and delete local history/temp files.
- Keep dependencies updated and scan uploads for malformed media where feasible.

## Development workflow for the coding agent

1. Inspect the repository, identify existing stack and features, and summarize the current architecture before changing files.
2. Check current Android SDK requirements and TikTok developer documentation; do not rely on outdated API assumptions.
3. Write an implementation plan with milestones and risks.
4. Build a minimal vertical slice first: bubble → paste URL → validate → select/authorized import → preview → share to TikTok.
5. Add official posting integration only if eligibility, API access, scopes, and review requirements are satisfied.
6. Implement settings for preset hashtags and caption editing.
7. Add tests for URL validation, redirects, file limits, settings persistence, upload state handling, and error cases.
8. Build and run the app; report exact commands, build results, remaining blockers, and any manual setup required.
9. Do not invent API keys, OAuth credentials, endpoints, or test results. Keep secrets in local configuration/server environment and document setup.

## Acceptance criteria

- User can enable/disable the floating bubble and grant/revoke its permission.
- Bubble opens a URL entry panel reliably on supported Android versions.
- Invalid, unsafe, private, or unsupported links produce clear messages.
- App can preview an authorized video or a user-imported video without silently degrading quality.
- Preset hashtags are editable in settings and automatically prefilled in the caption editor.
- User sees the final video, caption, and destination account/flow before taking the publish action.
- Publishing uses an approved API or a supported user-guided share flow; no password scraping or hidden UI automation.
- Status and failures are truthful, retryable, and logged without secrets.
- App builds successfully and setup instructions are documented.

## Deliverables

- Working Android project.
- `README.md` with prerequisites, build/run steps, permissions, configuration, and known platform limitations.
- This `AGENT.md` kept up to date with implementation decisions.
- Tests for core logic and a concise final implementation report.
