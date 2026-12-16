# Phase 5 test plan

## Session lifecycle
- Start a session from the dashboard; verify the active session survives navigation and process recreation.
- Complete a successful one-shot capture; verify the capture count increments once.
- Cancel or fail capture; verify the capture count does not increment.
- Resume an active session from the dashboard and end it from either the dashboard or floating panel.
- Hide the floating panel; verify the session remains active and can be resumed.

## Floating controls
- Grant overlay permission and start a session; verify the draggable panel and ongoing notification appear.
- Use Open, Hide and End controls; verify each action has the expected result.
- Deny overlay permission; verify the in-app session and capture/analysis flows still work.
- Revoke overlay permission in Android Settings; verify service startup fails safely without affecting local chess analysis.

## Privacy and platform
- Verify session preferences contain only start/end metadata, active state and capture count.
- Verify screenshots remain in the existing private cache path and are deleted after loading.
- Verify MediaProjection still presents Android consent for every capture and stops after one frame.
- Verify no accessibility service, game tapping, continuous capture or background board monitoring is present.

## Build/device coverage
- Run `gradle testDebugUnitTest` and `gradle assembleDebug` with JDK 17, Android SDK 35 and the configured NDK.
- Test on Android 10+ ARM64 and ARMv7+NEON devices; verify ABI-specific Stockfish selection remains unchanged.
- Exercise overlay permission and notification behavior on Android 13+ and Android 14+.
