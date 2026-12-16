package com.chesspilot.capture

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.ResultReceiver
import android.util.DisplayMetrics
import android.view.WindowManager
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import androidx.core.app.NotificationCompat
import com.chesspilot.MainActivity
import com.chesspilot.R
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** Captures one user-approved screen frame, writes it to app cache, then stops. */
class ScreenCaptureService : Service() {
    @Volatile private var receiver: ResultReceiver? = null
    @Volatile private var projection: MediaProjection? = null
    private var projectionCallback: MediaProjection.Callback? = null
    @Volatile private var imageReader: ImageReader? = null
    @Volatile private var virtualDisplay: VirtualDisplay? = null
    private var workerThread: HandlerThread? = null
    private var workerHandler: Handler? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var captureArmed = false
    @Volatile private var resultSent = false
    @Volatile private var cleaningUp = false
    @Volatile private var pendingResize: Pair<Int, Int>? = null
    private var densityDpi = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ScreenCaptureContract.ACTION_STOP) {
            finishFailure("Screen capture stopped.")
            return START_NOT_STICKY
        }

        receiver = intent?.parcelableReceiver()
        val resultCode = intent?.getIntExtra(ScreenCaptureContract.EXTRA_RESULT_CODE, 0) ?: 0
        val resultData = intent?.parcelableIntent(ScreenCaptureContract.EXTRA_RESULT_DATA)
        if (resultCode != Activity.RESULT_OK || resultData == null) {
            finishFailure("Screen capture permission was not provided.")
            return START_NOT_STICKY
        }

        try {
            createNotificationChannel()
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }

            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, resultData)
            workerThread = HandlerThread("ChessPilotScreenCapture").also { it.start() }
            workerHandler = Handler(workerThread!!.looper)

            projectionCallback = object : MediaProjection.Callback() {
                override fun onStop() {
                    if (!resultSent) finishFailure("Screen sharing was stopped by Android or the user.")
                    else cleanup(stopProjection = false)
                }

                override fun onCapturedContentResize(width: Int, height: Int) {
                    if (Build.VERSION.SDK_INT >= 34 && width > 0 && height > 0) {
                        resizeCaptureSurface(width, height)
                    }
                }
            }
            projection?.registerCallback(projectionCallback!!, workerHandler!!)

            val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val screenSize = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bounds = windowManager.maximumWindowMetrics.bounds
                bounds.width() to bounds.height()
            } else {
                @Suppress("DEPRECATION")
                val legacyMetrics = DisplayMetrics().also { windowManager.defaultDisplay.getRealMetrics(it) }
                legacyMetrics.widthPixels to legacyMetrics.heightPixels
            }
            val width = screenSize.first.coerceAtLeast(1)
            val height = screenSize.second.coerceAtLeast(1)
            densityDpi = resources.configuration.densityDpi.coerceAtLeast(1)

            val initialReader = createImageReader(width, height)
            imageReader = initialReader
            virtualDisplay = projection?.createVirtualDisplay(
                "ChessPilot One-shot Capture",
                width,
                height,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                initialReader.surface,
                null,
                workerHandler,
            ) ?: error("Android did not create the capture display.")
            pendingResize?.let { (pendingWidth, pendingHeight) ->
                pendingResize = null
                resizeCaptureSurface(pendingWidth, pendingHeight)
            }

            // Gives the user a moment to switch to the agreed chess game after granting capture.
            workerHandler?.postDelayed({
                if (!resultSent && !cleaningUp) captureArmed = true
            }, CAPTURE_WARMUP_MS)
            workerHandler?.postDelayed({
                if (!resultSent && !cleaningUp) {
                    finishFailure("Timed out waiting for a screen frame. Try capturing again.")
                }
            }, CAPTURE_TIMEOUT_MS)
        } catch (security: SecurityException) {
            finishFailure("Android denied screen capture: ${security.message ?: "permission unavailable"}")
        } catch (error: Exception) {
            finishFailure("Could not start screen capture: ${error.message ?: error.javaClass.simpleName}")
        }

        return START_NOT_STICKY
    }


    private fun createImageReader(width: Int, height: Int): ImageReader =
        ImageReader.newInstance(width.coerceAtLeast(1), height.coerceAtLeast(1), PixelFormat.RGBA_8888, 2).apply {
            setOnImageAvailableListener({ reader ->
                if (!captureArmed) {
                    reader.acquireLatestImage()?.close()
                } else {
                    captureOneFrame(reader)
                }
            }, workerHandler)
        }

    /** Android 14+ can let the user share a single app window; resize to that window. */
    private fun resizeCaptureSurface(width: Int, height: Int) {
        if (cleaningUp || resultSent) return
        if (imageReader == null || virtualDisplay == null) {
            pendingResize = width to height
            return
        }
        val oldReader = imageReader ?: return
        if (oldReader.width == width && oldReader.height == height) return
        runCatching {
            val replacement = createImageReader(width, height)
            virtualDisplay?.resize(width, height, densityDpi)
            virtualDisplay?.setSurface(replacement.surface)
            imageReader = replacement
            oldReader.setOnImageAvailableListener(null, null)
            oldReader.close()
        }.onFailure {
            finishFailure("Could not resize the captured app window: ${it.message ?: "unknown error"}")
        }
    }

    private fun captureOneFrame(reader: ImageReader) {
        if (resultSent || cleaningUp) return
        val image = try {
            reader.acquireLatestImage()
        } catch (error: Exception) {
            finishFailure("Could not read the screen image: ${error.message ?: "unknown error"}")
            return
        } ?: return

        var captureSaved = false
        var outputFile: File? = null
        try {
            image.use {
                val bitmap = image.toBitmap()
                val file = File(cacheDir, "chesspilot_capture_${UUID.randomUUID()}.png")
                outputFile = file
                try {
                    FileOutputStream(file).use { output ->
                        check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                            "Screenshot encoding failed."
                        }
                    }
                } finally {
                    bitmap.recycle()
                }
                resultSent = true
                receiver?.send(
                    ScreenCaptureContract.RESULT_CAPTURED,
                    Bundle().apply { putString(ScreenCaptureContract.RESULT_FILE_PATH, file.absolutePath) },
                )
                captureSaved = true
            }
            if (captureSaved) cleanup(stopProjection = true)
        } catch (error: Exception) {
            outputFile?.delete()
            finishFailure("Could not save the screenshot: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    private fun Image.toBitmap(): Bitmap {
        val plane = planes.firstOrNull() ?: error("The screen image had no pixel plane.")
        require(plane.pixelStride == 4) { "Unexpected screen pixel format." }
        val paddedWidth = width + (plane.rowStride - plane.pixelStride * width) / plane.pixelStride
        val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
        plane.buffer.rewind()
        padded.copyPixelsFromBuffer(plane.buffer)
        val cropped = Bitmap.createBitmap(padded, 0, 0, width, height)
        if (cropped !== padded) padded.recycle()
        return cropped
    }

    private fun finishFailure(message: String) {
        if (!resultSent) {
            resultSent = true
            receiver?.send(
                ScreenCaptureContract.RESULT_FAILED,
                Bundle().apply { putString(ScreenCaptureContract.RESULT_MESSAGE, message) },
            )
        }
        cleanup(stopProjection = true)
    }

    private fun cleanup(stopProjection: Boolean) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { cleanup(stopProjection) }
            return
        }
        if (cleaningUp) return
        cleaningUp = true
        runCatching { projectionCallback?.let { projection?.unregisterCallback(it) } }
        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { imageReader?.setOnImageAvailableListener(null, null) }
        runCatching { imageReader?.close() }
        imageReader = null
        if (stopProjection) runCatching { projection?.stop() }
        projection = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val stopIntent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureContract.ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openIntent = Intent(this, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            this,
            OPEN_REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_capture)
            .setContentTitle(getString(R.string.capture_notification_title))
            .setContentText(getString(R.string.capture_notification_text))
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, getString(R.string.stop_capture), stopPendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.capture_notification_channel),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = getString(R.string.capture_notification_description) }
            (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
                .createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        cleanup(stopProjection = true)
        workerThread?.quitSafely()
        workerThread = null
        workerHandler = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun Intent.parcelableReceiver(): ResultReceiver? =
        if (Build.VERSION.SDK_INT >= 33) {
            getParcelableExtra(ScreenCaptureContract.EXTRA_RECEIVER, ResultReceiver::class.java)
        } else {
            getParcelableExtra(ScreenCaptureContract.EXTRA_RECEIVER)
        }

    @Suppress("DEPRECATION")
    private fun Intent.parcelableIntent(key: String): Intent? =
        if (Build.VERSION.SDK_INT >= 33) getParcelableExtra(key, Intent::class.java) else getParcelableExtra(key)

    companion object {
        private const val CHANNEL_ID = "chesspilot_screen_capture"
        private const val NOTIFICATION_ID = 2101
        private const val STOP_REQUEST_CODE = 2102
        private const val OPEN_REQUEST_CODE = 2103
        private const val CAPTURE_WARMUP_MS = 6_000L
        private const val CAPTURE_TIMEOUT_MS = 20_000L
    }
}
