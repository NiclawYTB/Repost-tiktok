# TikTok link resolver

This JVM module validates a TikTok video URL, extracts its public video ID, and coordinates
injected media providers. It returns a direct HTTPS media URL only after a provider reports
that it is available. It exposes explicit failure states for invalid links, unavailable/private
media, authentication and rate limits.

The public project [Archimetrix/Ultimate-Downloader](https://github.com/Archimetrix/Ultimate-Downloader)
was reviewed as a reference for its resolver/fallback architecture (page metadata, item ID,
multiple media candidates and session-aware failure handling). Its implementation has not
been copied. No license file was found in the upstream repository, so its code is not treated
as reusable source.

The Android app must not reverse-engineer private endpoints, reuse browser cookies, bypass
anti-bot controls, or evade rate limits. A concrete provider must use an authorized source or
user-selected file and be separately integrated into the UI/download flow. This is a tested
integration seam, not yet an operational TikTok downloader.

Test: `./gradlew :link-resolver:test`
