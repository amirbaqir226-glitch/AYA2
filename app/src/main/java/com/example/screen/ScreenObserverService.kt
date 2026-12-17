package com.example.screen

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ScreenObservationState(
    val isObserving: Boolean = false,
    val usingMediaProjection: Boolean = false,
    val lastObservationText: String = "",
    val lastCapturedAtMs: Long = 0L
)

class ScreenObserverService : Service() {

    companion object {
        private const val TAG = "ScreenObserverService"
        private const val CHANNEL_ID = "aya_screen_observer_channel"
        private const val NOTIF_ID = 4088

        const val ACTION_START = "com.aya.ai.assistant.ACTION_SCREEN_START"
        const val ACTION_STOP = "com.aya.ai.assistant.ACTION_SCREEN_STOP"
        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"

        private val _state = MutableStateFlow(ScreenObservationState())
        val state: StateFlow<ScreenObservationState> = _state.asStateFlow()

        @Volatile
        private var latestBitmap: Bitmap? = null

        fun getLatestProjectedBitmap(): Bitmap? = latestBitmap

        fun startWithProjection(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenObserverService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, ScreenObserverService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        /**
         * Lightweight in-app live screen snapshot when OS-wide MediaProjection wasn't granted yet.
         */
        fun captureWindowFallback(activity: Activity?): Bitmap? {
            val view = activity?.window?.decorView ?: return null
            if (view.width <= 0 || view.height <= 0) return null
            return try {
                val targetW = (view.width / 2).coerceIn(320, 720)
                val targetH = (view.height * targetW / view.width).coerceIn(320, 1280)
                val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.scale(targetW.toFloat() / view.width, targetH.toFloat() / view.height)
                view.draw(canvas)
                bmp
            } catch (e: Exception) {
                Log.w(TAG, "Window snapshot fallback skipped: ${e.message}")
                null
            }
        }
    }

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    "مراقبة الشاشة الحية - آية",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            teardownProjection()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }

        if (resultCode != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIF_ID, buildNotif())
        try {
            val mgr = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val proj = mgr.getMediaProjection(resultCode, data)
            mediaProjection = proj

            val dm = resources.displayMetrics
            val width = (dm.widthPixels / 2).coerceIn(360, 720)
            val height = (dm.heightPixels / 2).coerceIn(640, 1280)
            val reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            imageReader = reader
            reader.setOnImageAvailableListener({ r ->
                val img = try { r.acquireLatestImage() } catch (_: Exception) { null } ?: return@setOnImageAvailableListener
                try {
                    val plane = img.planes.firstOrNull() ?: return@setOnImageAvailableListener
                    val buffer = plane.buffer
                    val pixelStride = plane.pixelStride
                    val rowStride = plane.rowStride
                    val rowPadding = rowStride - pixelStride * width
                    val bmp = Bitmap.createBitmap(
                        width + rowPadding / pixelStride,
                        height,
                        Bitmap.Config.ARGB_8888
                    )
                    bmp.copyPixelsFromBuffer(buffer)
                    latestBitmap = Bitmap.createBitmap(bmp, 0, 0, width, height)
                    _state.value = _state.value.copy(
                        isObserving = true,
                        usingMediaProjection = true,
                        lastCapturedAtMs = System.currentTimeMillis()
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Frame capture error: ${e.message}")
                } finally {
                    img.close()
                }
            }, null)

            virtualDisplay = proj?.createVirtualDisplay(
                "AyaScreenObserver",
                width,
                height,
                dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader.surface,
                null,
                null
            )
            _state.value = _state.value.copy(isObserving = true, usingMediaProjection = true)
        } catch (e: Exception) {
            Log.e(TAG, "MediaProjection setup failed", e)
            teardownProjection()
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun buildNotif(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenObserverService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("AYA تراقب الشاشة معك")
            .setContentText("تتفاعل تلقائياً مع ما يظهر على الشاشة")
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إيقاف", stop)
            .setOngoing(true)
            .build()
    }

    private fun teardownProjection() {
        try { virtualDisplay?.release() } catch (_: Exception) { }
        try { imageReader?.close() } catch (_: Exception) { }
        try { mediaProjection?.stop() } catch (_: Exception) { }
        virtualDisplay = null
        imageReader = null
        mediaProjection = null
        latestBitmap = null
        _state.value = ScreenObservationState()
    }

    override fun onDestroy() {
        teardownProjection()
        super.onDestroy()
    }
}
