# Phase 2 device test plan

Run these checks on real devices before calling Phase 2 release-ready.

## Permission and capture flow

- [ ] Android 13+: fresh install requests notification permission only after the user taps Capture screen.
- [ ] Denying notification permission prevents starting capture and explains how to enable notifications.
- [ ] Granting notification permission opens Android's MediaProjection consent UI.
- [ ] Cancelling MediaProjection consent returns to the calibration screen without starting a service.
- [ ] Approving consent starts a `mediaProjection` foreground service and posts the ChessPilot capture notification with a Stop action.
- [ ] The selected app window is captured when the Android screen-sharing UI offers app-window selection.
- [ ] Full-display selection captures the board that is visible after the short warm-up.
- [ ] The capture notification Stop action ends the service and returns a useful status message.
- [ ] Stopping projection from Android system controls releases the service and capture resources.
- [ ] Android 8–12 devices work without the Android 13 notification permission prompt.

## Capture sizing and lifecycle

- [ ] Android 14+: selecting an app window triggers a correctly sized `ImageReader` surface.
- [ ] Rotating the device during capture updates the virtual display and capture surface.
- [ ] Only one VirtualDisplay is created per consent token.
- [ ] The service stops after one frame is saved.
- [ ] Repeated captures request fresh system consent each time.

## Calibration

- [ ] A captured screenshot is displayed at its original aspect ratio.
- [ ] All four corner handles can be dragged independently.
- [ ] Touching away from a handle does not move a corner.
- [ ] Crossed, concave, tiny, or out-of-bounds corner shapes are rejected.
- [ ] Generate grid produces a square, perspective-corrected board with 8 rows and 8 columns.
- [ ] Reset corners restores the default inset quadrilateral.

## Profiles and privacy

- [ ] Select White at bottom and Black at bottom, save profiles, leave the screen, return, and confirm orientation is restored.
- [ ] Save a profile, leave the screen, return, and load the saved profile.
- [ ] Duplicate names replace the previous profile rather than creating duplicate entries.
- [ ] Delete removes a profile.
- [ ] At most 20 profiles are retained.
- [ ] Profile data contains names and normalized corner coordinates only.
- [ ] Captured PNGs remain in app-private cache and are not uploaded.

## Build checks

- [ ] `gradle testDebugUnitTest assembleDebug` passes in GitHub Actions.
- [ ] Install and launch the debug APK on at least one Android 13+ device and one earlier supported device.
- [ ] Check Logcat for foreground-service, MediaProjection, ImageReader, and bitmap warnings.
