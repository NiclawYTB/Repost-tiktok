# Floating Bubble — isolated Android overlay feature

This is a starter overlay module for the Repost-tiktok Android app. It is intentionally kept separate from the existing UI branch.

## Included
- Opt-in service that checks Android's overlay permission.
- Draggable round bubble; last X/Y position is stored locally.
- Compact dark link panel with input, Continue, and Close.
- HTTPS TikTok host validation (validation only, no downloading).
- Explicit handoff intent and URL extra for the main app.

## Host app integration
1. Add this module to `settings.gradle.kts` (for example `include(":overlay")`) and configure its Android library plugin/dependencies according to the host project's Gradle convention.
2. Merge `src/main/AndroidManifest.xml` into the app manifest. Keep the service non-exported and add `SYSTEM_ALERT_WINDOW`.
3. From an in-app settings toggle, explain the overlay permission and direct the user to `Settings.ACTION_MANAGE_OVERLAY_PERMISSION` with the package URI. Check `Settings.canDrawOverlays(context)` after returning.
4. Start `FloatingBubbleService` only when the user opted in and permission is granted; stop it to disable/hide the bubble.
5. Handle `dev.reposttiktok.action.PREPARE_LINK` in the main activity (or route through a verified deep link) and read `dev.reposttiktok.extra.TIKTOK_URL`. Send the link to the app's existing link-preparation screen; do not duplicate its download/preparation logic.
6. Implement an Android 13+ notification/foreground-service policy appropriate to the app's target SDK and distribution channel before shipping long-running overlay behavior.

## Limitations / validation
- The repository's current documented state is a greenfield plan with no Android Gradle app, manifest, or main activity yet. This feature therefore cannot be fully wired into the main UI or built as an integrated APK in this branch.
- The panel uses native Android Views to avoid assuming Compose dependencies in a host project that does not yet exist.
- Clipboard auto-read is intentionally not implemented: modern Android restricts background clipboard access. Add a user-initiated Paste button inside a visible activity if needed.
- Position is persisted in SharedPreferences. Bounds are clamped at zero; a production integration should clamp to available display/insets and test rotation/multi-window.
- URL validation is not authorization to download/repost. Use an authorized source or user-imported media, then require review and explicit publishing consent.
- No emulator/device tests or Gradle build were run because the repository does not yet contain a Gradle Android project.
