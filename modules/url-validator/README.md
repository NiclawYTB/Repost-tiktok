# Pure Kotlin TikTok URL validator

Validates URL syntax and host only. It does not download media, follow redirects, authenticate, or establish repost rights.

- HTTPS only; rejects credentials and unusual ports.
- Allows tiktok.com and subdomains with hostname-boundary checks (including vm.tiktok.com and vt.tiktok.com).
- Rejects lookalike domains, IP literals, malformed, empty, control-character, and overlong input.
- Returns normalized URL and structured error reasons.

Files are dependency-free Kotlin/JVM; tests use JUnit 4. Adapt package/module path when the Android project is consolidated. No Gradle build was possible on this branch because no build files are present.
