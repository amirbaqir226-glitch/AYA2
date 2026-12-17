package com.example.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

data class FloatingCompanionState(
    val isActiveOnScreen: Boolean = false,
    val isFlying: Boolean = false,
    val characterName: String = "آية",
    val isFemale: Boolean = true,
    val lastBubbleText: String = ""
)

class FloatingCompanionService : Service() {

    companion object {
        private const val TAG = "FloatingCompanion"
        private const val CHANNEL_ID = "aya_floating_channel"
        private const val NOTIF_ID = 4041

        const val ACTION_SHOW = "com.aya.ai.assistant.ACTION_SHOW_COMPANION"
        const val ACTION_HIDE = "com.aya.ai.assistant.ACTION_HIDE_COMPANION"
        const val ACTION_TOGGLE_FLY = "com.aya.ai.assistant.ACTION_TOGGLE_FLY"
        const val ACTION_BUBBLE = "com.aya.ai.assistant.ACTION_BUBBLE"

        const val EXTRA_NAME = "extra_name"
        const val EXTRA_FEMALE = "extra_female"
        const val EXTRA_FLY = "extra_fly"
        const val EXTRA_BUBBLE = "extra_bubble"

        private val _state = MutableStateFlow(FloatingCompanionState())
        val state: StateFlow<FloatingCompanionState> = _state.asStateFlow()

        fun startOrUpdate(context: Context, name: String, isFemale: Boolean, fly: Boolean) {
            if (!Settings.canDrawOverlays(context)) return
            val intent = Intent(context, FloatingCompanionService::class.java).apply {
                action = ACTION_SHOW
                putExtra(EXTRA_NAME, name)
                putExtra(EXTRA_FEMALE, isFemale)
                putExtra(EXTRA_FLY, fly)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun sendBubble(context: Context, message: String) {
            if (!_state.value.isActiveOnScreen) return
            val intent = Intent(context, FloatingCompanionService::class.java).apply {
                action = ACTION_BUBBLE
                putExtra(EXTRA_BUBBLE, message)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingCompanionService::class.java).apply {
                action = ACTION_HIDE
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var flyJob: Job? = null
    private var windowManager: WindowManager? = null
    private var rootView: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var bubbleTextView: TextView? = null
    private var actionsRow: LinearLayout? = null
    private var avatarImage: ImageView? = null
    private var nameBadge: TextView? = null
    private var flyBtn: TextView? = null

    private var screenW = 1080
    private var screenH = 1920
    private var vx = 8
    private var vy = 6

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        updateScreenBounds()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> {
                dismissOverlay()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_FLY -> {
                val nextFly = !_state.value.isFlying
                _state.value = _state.value.copy(isFlying = nextFly)
                updateFlyButtonLabel(nextFly)
                if (nextFly) startFlyingLoop() else stopFlyingLoop()
            }
            ACTION_BUBBLE -> {
                val msg = intent.getStringExtra(EXTRA_BUBBLE).orEmpty()
                if (msg.isNotBlank()) showTempBubble(msg)
            }
            else -> {
                if (!Settings.canDrawOverlays(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                val charName = intent?.getStringExtra(EXTRA_NAME) ?: _state.value.characterName
                val isFemale = intent?.getBooleanExtra(EXTRA_FEMALE, true) ?: true
                val fly = intent?.getBooleanExtra(EXTRA_FLY, false) ?: false

                startForeground(NOTIF_ID, buildNotification(charName))
                _state.value = FloatingCompanionState(
                    isActiveOnScreen = true,
                    isFlying = fly,
                    characterName = charName,
                    isFemale = isFemale
                )
                ensureOverlayAttached(charName, isFemale)
                updateFlyButtonLabel(fly)
                if (fly) startFlyingLoop() else stopFlyingLoop()
            }
        }
        return START_STICKY
    }

    private fun ensureOverlayAttached(charName: String, isFemale: Boolean) {
        if (rootView != null) {
            nameBadge?.text = charName
            avatarImage?.setImageResource(
                if (isFemale) R.drawable.img_aya_female_avatar else R.drawable.img_aya_male_avatar
            )
            return
        }

        val density = resources.displayMetrics.density
        fun dp(v: Int): Int = (v * density).toInt()

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        val bubble = TextView(this).apply {
            visibility = View.GONE
            setTextColor(Color.WHITE)
            textSize = 12f
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E6101F33"))
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor("#00E5FF"))
            }
        }
        bubbleTextView = bubble

        val avatarFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#D90D1B2A"))
                cornerRadius = dp(24).toFloat()
                setStroke(dp(2), Color.parseColor(if (isFemale) "#00E5FF" else "#FFB703"))
            }
        }

        val img = ImageView(this).apply {
            setImageResource(
                if (isFemale) R.drawable.img_aya_female_avatar else R.drawable.img_aya_male_avatar
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(dp(64), dp(64))
            clipToOutline = true
        }
        avatarImage = img

        val badge = TextView(this).apply {
            text = charName
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 11f
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(2), dp(4), dp(2))
        }
        nameBadge = badge

        avatarFrame.addView(img)
        avatarFrame.addView(badge)

        val menuRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            visibility = View.GONE
            setPadding(dp(4), dp(6), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#EB0A1422"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#274263"))
            }
        }
        actionsRow = menuRow

        fun makeActionChip(label: String, bgHex: String, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 11f
                setPadding(dp(8), dp(6), dp(8), dp(6))
                val lp = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { setMargins(dp(3), 0, dp(3), 0) }
                layoutParams = lp
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(bgHex))
                    cornerRadius = dp(10).toFloat()
                }
                setOnClickListener { onClick() }
            }
        }

        val flyButton = makeActionChip("طيران", "#007EA7") {
            val next = !_state.value.isFlying
            _state.value = _state.value.copy(isFlying = next)
            updateFlyButtonLabel(next)
            if (next) startFlyingLoop() else stopFlyingLoop()
        }
        flyBtn = flyButton

        val hiButton = makeActionChip("مرحبا", "#1E3554") {
            showTempBubble("هلا! ${_state.value.characterName} وياك على الشاشة ✨")
        }

        val closeButton = makeActionChip("إخفاء ✕", "#B00020") {
            dismissOverlay()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }

        menuRow.addView(flyButton)
        menuRow.addView(hiButton)
        menuRow.addView(closeButton)

        container.addView(bubble)
        container.addView(avatarFrame)
        container.addView(menuRow)

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(24)
            y = dp(180)
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        avatarFrame.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) moved = true
                    params.x = (startX + dx).coerceIn(0, (screenW - dp(88)).coerceAtLeast(100))
                    params.y = (startY + dy).coerceIn(dp(24), (screenH - dp(140)).coerceAtLeast(200))
                    try {
                        windowManager?.updateViewLayout(container, params)
                    } catch (_: Exception) { }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val row = actionsRow
                        row?.visibility = if (row?.visibility == View.VISIBLE) View.GONE else View.VISIBLE
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager?.addView(container, params)
            rootView = container
            layoutParams = params
            showTempBubble("أهلاً! تقدر تحركني أو تطيرني ✨")
        } catch (e: Exception) {
            Log.e(TAG, "Unable to attach floating overlay", e)
            stopSelf()
        }
    }

    private fun updateFlyButtonLabel(flying: Boolean) {
        flyBtn?.text = if (flying) "إيقاف" else "طيران"
    }

    private fun showTempBubble(message: String) {
        val tv = bubbleTextView ?: return
        tv.text = message
        tv.visibility = View.VISIBLE
        _state.value = _state.value.copy(lastBubbleText = message)
        serviceScope.launch {
            delay(3200)
            if (tv.text == message) {
                tv.visibility = View.GONE
            }
        }
    }

    private fun startFlyingLoop() {
        flyJob?.cancel()
        flyJob = serviceScope.launch {
            val view = rootView ?: return@launch
            val params = layoutParams ?: return@launch
            val margin = (resources.displayMetrics.density * 90).toInt()
            while (isActive && _state.value.isFlying) {
                params.x += vx
                params.y += vy
                if (params.x <= 0 || params.x >= (screenW - margin).coerceAtLeast(100)) {
                    vx = -vx
                }
                if (params.y <= 80 || params.y >= (screenH - margin * 2).coerceAtLeast(240)) {
                    vy = -vy
                }
                try {
                    windowManager?.updateViewLayout(view, params)
                } catch (_: Exception) {
                    break
                }
                delay(33L)
            }
        }
    }

    private fun stopFlyingLoop() {
        flyJob?.cancel()
        flyJob = null
    }

    private fun dismissOverlay() {
        stopFlyingLoop()
        rootView?.let { v ->
            try {
                windowManager?.removeView(v)
            } catch (_: Exception) { }
        }
        rootView = null
        layoutParams = null
        _state.value = _state.value.copy(isActiveOnScreen = false, isFlying = false)
    }

    private fun updateScreenBounds() {
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager?.defaultDisplay?.getMetrics(dm)
        if (dm.widthPixels > 0 && dm.heightPixels > 0) {
            screenW = dm.widthPixels
            screenH = dm.heightPixels
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.floating_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.floating_channel_desc)
            }
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(charName: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        val hideIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingCompanionService::class.java).apply { action = ACTION_HIDE },
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("AYA — $charName")
            .setContentText("الشخصية العائمة نشطة على الشاشة")
            .setContentIntent(openIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "إخفاء", hideIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        dismissOverlay()
        serviceScope.cancel()
        super.onDestroy()
    }
}
