# Repost-tiktok — Link validation & media handling design

This document defines a safe, maintainable contract for accepting TikTok links and preparing videos for the app. It is intentionally provider-neutral: it does not describe scraping, private endpoints, cookie extraction, or bypassing TikTok access controls.

## Product rule

A TikTok URL is a reference, not proof of permission to download or repost the video. Only process content the user owns or has explicit permission to reuse. If a link cannot be accessed through an authorized integration or supported user flow, explain the limitation and offer local video import instead.

## User flow

1. User pastes a URL or chooses a video from device storage.
2. App validates and normalizes the URL without making a network request yet.
3. App displays the resolved/canonical link and asks the user to continue.
4. An approved source adapter may retrieve authorized metadata or media. If no approved adapter is configured, show a clear “Link import not supported yet” state and offer Android Photo Picker/SAF.
5. Imported/local media is inspected, previewed, and checked for supported type/size/duration.
6. User edits caption and hashtags.
7. App opens a supported TikTok share/upload handoff or uses a reviewed official posting API.
8. User explicitly confirms publication; app never marks a post as published without reliable confirmation.

## URL validation contract

Implement pure Kotlin validation first, independent of downloader/network code.

### Accept
- HTTPS://www.tiktok.com/...
- HTTPS://tiktok.com/...
- Known TikTok short-link hosts only when explicitly allowlisted and safely resolved in a dedicated redirect resolver.

### Reject
- Non-HTTPS schemes (http, file, content, javascript, data, etc.).
- URLs whose parsed host is not an exact allowlisted TikTok hostname or subdomain boundary.
- Username/password URL components.
- Unexpected ports, malformed hostnames, control characters, empty URLs, excessive URL length.
- Localhost, private IP, link-local, multicast, and reserved IP destinations.
- Any redirect chain that leaves the allowlist or exceeds a small hop limit.
- Redirects to non-HTTPS locations or suspicious encoded/obfuscated hostnames.

Do not use string contains("tiktok.com") as host validation. Parse with android.net.Uri or a well-tested URI parser and compare normalized hostnames exactly.

### Short-link resolver (only if implemented)
- HTTPS only; strict host allowlist.
- Maximum 5 redirects.
- No cookies, browser session import, or TikTok account credentials.
- No arbitrary URL fetches from user input.
- Block private/reserved IP destinations and re-check every redirect target.
- Set connection/read timeouts and a maximum response size.
- Return a structured error instead of silently falling back to unsafe behavior.
- Do not use the resolver to circumvent private video permissions, bot controls, or platform restrictions.

## Media import contract

Prefer Android Photo Picker or Storage Access Framework for user-selected local files.

Create a repository interface, for example:

    interface MediaImporter {
        suspend fun importFromUri(uri: Uri): MediaImportResult
    }

    sealed interface MediaImportResult {
        data class Ready(val media: MediaDraft) : MediaImportResult
        data class Rejected(val reason: MediaImportError) : MediaImportResult
    }

The exact names may be adapted to existing code. Keep media import separate from Compose UI and link parsing.

### Validation
- Confirm content resolver MIME type and inspect actual container/codec metadata where possible.
- Allow only supported video formats.
- Enforce configurable maximum file size and duration.
- Reject zero-byte files, malformed metadata, and unreadable URIs.
- Avoid trusting extension or MIME declaration alone.
- Use app cache for temporary copies; preserve original where possible.
- Do not re-encode by default. If transcoding is required, tell the user and retain a quality option.
- Clean up abandoned temporary files only after ensuring no draft or active upload references them.

### Quality reporting
Display available facts (resolution, duration, file size, codec if detected). Never claim “maximum quality” unless the source format/stream actually provides that quality. Keep original media unchanged by default.

## Data models

Suggested provider-neutral types:

    data class ValidatedVideoUrl(
        val original: String,
        val canonical: String?,
        val host: String
    )

    data class MediaDraft(
        val uri: Uri,
        val displayName: String,
        val mimeType: String,
        val sizeBytes: Long?,
        val durationMs: Long?,
        val width: Int?,
        val height: Int?,
        val source: MediaSource
    )

    enum class MediaSource {
        DEVICE_PICKER,
        AUTHORIZED_PROVIDER,
        USER_SHARED_FILE
    }

Adapt to existing project models rather than creating duplicate types.

## Errors and UI states

Use actionable, user-friendly states:
- Empty or malformed link
- Unsupported host
- Short link cannot be resolved
- Video is private/unavailable/deleted
- Import source not authorized or unsupported
- User must select a local file
- Unsupported format
- File too large or too long
- Storage unavailable
- Import cancelled
- Network timeout / retry possible
- Ready for preview

Never expose raw stack traces in UI. Log diagnostics without private URLs, auth tokens, or media content.

## Security and privacy
- Do not collect TikTok passwords or import browser cookies.
- Do not use unofficial private API endpoints or reverse-engineered download services.
- Do not remove creator watermarks or attribution without rights-holder permission.
- Avoid sending user media to a backend unless required, disclosed, and secured.
- Keep OAuth tokens out of logs and local plain-text files; use official authorization and Android secure storage if applicable.
- Ask for minimum Android permissions.
- Protect against SSRF, unsafe redirects, malicious files, ZIP/path traversal if archive handling is ever added, and resource exhaustion.

## Tests required
Pure unit tests for:
- Valid exact TikTok hosts and subdomains
- Lookalike domains (tiktok.com.evil.example, evil-tiktok.com)
- Non-HTTPS schemes
- Embedded credentials and unexpected ports
- Unicode/punycode or malformed hosts
- Empty and overlong input
- Redirect allowlist/hop limit if resolver exists
- MIME mismatch and file size/duration boundaries
- Hashtag/caption composition does not alter media data

## Implementation boundary
This module should provide validated URL objects and safe local/authorized media drafts to the app. It must not own app navigation, the floating bubble window, settings screens, or final posting UI. Use the existing app's ViewModel/navigation contracts to hand off results.

## Definition of done
- URL validation is pure, unit-tested, and rejects lookalike domains.
- Local video import works using Android's supported picker.
- Video metadata and preview data are available to the UI.
- No unauthorized downloader or hidden platform automation is introduced.
- Errors, permission needs, and limitations are visible and honest.
- Build and tests are run; results are documented accurately.
