package com.chesspilot.capture

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ResultReceiver

object ScreenCaptureContract {
    const val ACTION_STOP = "com.chesspilot.capture.STOP"
    const val EXTRA_RESULT_CODE = "capture_result_code"
    const val EXTRA_RESULT_DATA = "capture_result_data"
    const val EXTRA_RECEIVER = "capture_receiver"
    const val RESULT_FILE_PATH = "capture_file_path"
    const val RESULT_MESSAGE = "capture_message"
    const val RESULT_CAPTURED = 1
    const val RESULT_FAILED = 2

    fun receiver(onResult: (Int, Bundle?) -> Unit): ResultReceiver =
        object : ResultReceiver(Handler(Looper.getMainLooper())) {
            override fun onReceiveResult(resultCode: Int, resultData: Bundle?) {
                onResult(resultCode, resultData)
            }
        }
}
