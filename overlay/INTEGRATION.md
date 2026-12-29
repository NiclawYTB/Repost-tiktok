# Host integration contract

## Settings toggle
The host settings UI should show an explicit switch and a short explanation, e.g.
“Floating bubble appears above other apps so you can open Repost-tiktok quickly.
Android requires a special overlay permission. The bubble can be hidden at any time.”

- When user enables: call `OverlayPermission.isGranted(context)`.
- If false, launch `OverlayPermission.requestFromActivity(activity)`; re-check in
  `onResume()` when returning from system settings.
- If true, call `OverlayPermission.start(context)` and reflect the enabled state.
- When user disables, call `OverlayPermission.stop(context)`.
- Re-check permission when app resumes; if revoked, show disabled state and do
  not attempt to restart the overlay.

## Main activity link handoff
Register an intent filter for the action
`dev.reposttiktok.action.PREPARE_LINK` only if you want to receive the service
broadcast-like activity intent. The service uses `startActivity()`, so route it
in your launcher/appropriate activity by checking:
- action: `dev.reposttiktok.action.PREPARE_LINK`
- extra: `dev.reposttiktok.extra.TIKTOK_URL`

Forward the value into the existing link-preparation navigation/ViewModel. Validate
again in the main app; never trust an overlay-originated extra blindly. Do not
perform download or repost work inside the overlay service.

## Android 10+ clipboard
Clipboard access occurs only after the user taps the visible “Coller” button.
Do not read clipboard from the background service or on a timer.

## Build integration
The repo has no checked-in root Gradle settings/build scripts or app module in
the currently documented baseline. The overlay source is an integration-ready
feature folder, not a standalone APK. Once the main Android project is available,
configure this folder as an Android library module, merge its manifest, and
compile using the project's pinned AGP/Kotlin versions rather than introducing
an arbitrary toolchain version here.
