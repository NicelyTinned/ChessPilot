# Android permissions and capture lifecycle

## Phase 2 permissions

- `FOREGROUND_SERVICE`: required for the capture foreground service.
- `FOREGROUND_SERVICE_MEDIA_PROJECTION`: required for a media-projection foreground service on Android 14+.
- `POST_NOTIFICATIONS`: requested on Android 13+ so the foreground notification and its Stop action are visible in the notification UI.
- `MediaProjectionManager.createScreenCaptureIntent()`: launches Android's system consent UI. Approval is requested for every capture session.

The capture service is declared `android:exported="false"` and `android:foregroundServiceType="mediaProjection"`. It starts only after the user grants screen-capture consent, displays an ongoing notification with a Stop action, takes one frame, writes it to private app cache, and releases the projection resources.

No `SYSTEM_ALERT_WINDOW`, accessibility-service, or notification runtime permission is requested in Phase 2. Those features are not implemented yet.

## Privacy

Screenshots are saved only in the app's private cache. No network upload exists. Saved calibration profiles contain normalized corner coordinates and a name; they do not retain the screenshot.
