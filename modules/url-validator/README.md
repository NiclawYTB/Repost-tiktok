# Pure Kotlin TikTok URL validator

Validates URL syntax and host only. It does not download media, follow redirects, authenticate, or establish repost rights.

- HTTPS only; rejects credentials and unusual ports.
- Allows tiktok.com and subdomains with hostname-boundary checks (including vm.tiktok.com and vt.tiktok.com).
- Rejects lookalike domains, IP literals, malformed, empty, control-character, and overlong input.
- Returns normalized URL and structured error reasons.

Gradle module `:url-validator`, dependency-free Kotlin/JVM, used by `:app` and `:overlay`. Tests use JUnit 4: `./gradlew :url-validator:test`.
