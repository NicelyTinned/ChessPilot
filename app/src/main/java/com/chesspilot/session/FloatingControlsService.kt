package com.chesspilot.session

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.chesspilot.MainActivity
import com.chesspilot.R

/** Explicit, visible floating controls. It never reads or clicks the game UI. */
class FloatingControlsService : Service() {
    private var windowManager: WindowManager? = null
    private var panel: LinearLayout? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, notification())
        showPanel()
    }

    private fun showPanel() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 14, 18, 14)
            setBackgroundColor(0xEE20242B.toInt())
        }
        layout.addView(TextView(this).apply { text = "ChessPilot • session active"; setTextColor(-1); textSize = 14f })
        layout.addView(Button(this).apply {
            text = "open ChessPilot"
            setOnClickListener {
                val open = Intent(this@FloatingControlsService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                startActivity(open)
            }
        })
        layout.addView(Button(this).apply { text = "hide controls"; setOnClickListener { stopSelf() } })
        layout.addView(Button(this).apply {
            text = "end session"
            setOnClickListener { SessionRepository(this@FloatingControlsService).end(); stopSelf() }
        })
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END; x = 16; y = 120 }
        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        layout.setOnTouchListener { view: View, event: MotionEvent ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> { startX = params.x; startY = params.y; touchX = event.rawX; touchY = event.rawY; true }
                MotionEvent.ACTION_MOVE -> { params.x = (startX + touchX - event.rawX).toInt(); params.y = (startY + event.rawY - touchY).toInt(); runCatching { windowManager?.updateViewLayout(view, params) }; true }
                else -> false
            }
        }
        panel = layout
        runCatching { windowManager?.addView(layout, params) }.onFailure { stopSelf() }
    }

    private fun notification(): Notification = NotificationCompat.Builder(this, CHANNEL)
        .setSmallIcon(R.drawable.ic_stat_capture).setContentTitle("ChessPilot session controls")
        .setContentText("Floating controls are visible. Tap to return to ChessPilot.")
        .setOngoing(true).build()

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL, "Floating controls", NotificationManager.IMPORTANCE_LOW))
    }

    override fun onDestroy() {
        panel?.let { runCatching { windowManager?.removeView(it) } }
        panel = null
        super.onDestroy()
    }

    companion object { private const val CHANNEL = "chesspilot_floating"; private const val NOTIFICATION_ID = 7312 }
}
