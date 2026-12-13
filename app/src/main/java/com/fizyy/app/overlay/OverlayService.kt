package com.fizyy.app.overlay

import android.app.*
import android.content.*
import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.Toast
import com.fizyy.app.settings.FizSettings
import kotlin.math.abs
import kotlin.math.roundToInt

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var floating: FloatingView? = null
    private lateinit var lp: WindowManager.LayoutParams
    private var panel = false
    private var hidden = false
    private var expanded = false

    companion object {
        const val ACTION_SHOW = "com.fizyy.app.SHOW"
        const val ACTION_HIDE = "com.fizyy.app.HIDE"
        const val ACTION_TOGGLE = "com.fizyy.app.TOGGLE"
    }

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).roundToInt()

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        FizSettings.defaults(this)
        createNotificationChannel()
        startForeground(41, makeNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> hideBubble()
            ACTION_SHOW -> showBubble()
            ACTION_TOGGLE -> if (hidden || floating == null) showBubble() else hideBubble()
            else -> if (floating == null) showBubble()
        }
        return START_STICKY
    }

    private fun showBubble() {
        hidden = false
        if (floating == null) {
            panel = false
            val view = FloatingView()
            floating = view
            val edgeMode = FizSettings.getString(this, "bubble_mode", "circle") == "edge"
            val overlayWidth = if (edgeMode) dp(FizSettings.getInt(this, "edge_thickness", 5))
                else dp(FizSettings.getInt(this, "bubble_width", 48))
            val overlayHeight = if (edgeMode) dp(FizSettings.getInt(this, "edge_length", 100))
                else dp(FizSettings.getInt(this, "bubble_height", 48))
            lp = WindowManager.LayoutParams(
                overlayWidth,
                overlayHeight,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                if (edgeMode) {
                    gravity = Gravity.TOP or Gravity.RIGHT
                    x = 0
                    y = ((resources.displayMetrics.heightPixels - overlayHeight) / 2).coerceAtLeast(0)
                } else {
                    gravity = Gravity.TOP or Gravity.START
                    x = FizSettings.getInt(this@OverlayService, "bubble_x", dp(16))
                    y = FizSettings.getInt(this@OverlayService, "bubble_y", dp(220))
                }
            }
            try {
                wm.addView(view, lp)
            } catch (e: Exception) {
                floating = null
                stopSelf()
            }
        } else {
            floating?.visibility = View.VISIBLE
            floating?.invalidate()
        }
        updateNotification()
    }

    private fun hideBubble() {
        hidden = true
        if (panel) closePanel()
        floating?.visibility = View.GONE
        updateNotification()
    }

    private fun openPanel() {
        panel = true
        expanded = false
        lp.width = dp(FizSettings.getInt(this, "panel_width", 270))
        lp.height = dp(FizSettings.getInt(this, "panel_height", 350))
        if (FizSettings.getString(this, "bubble_mode", "circle") == "edge") {
            lp.gravity = Gravity.TOP or Gravity.START
            lp.x = (resources.displayMetrics.widthPixels - lp.width - dp(8)).coerceAtLeast(0)
            lp.y = ((resources.displayMetrics.heightPixels - lp.height) / 2).coerceAtLeast(0)
        }
        clampPosition()
        floating?.invalidate()
        floating?.let { try { wm.updateViewLayout(it, lp) } catch (_: Exception) {} }
    }

    private fun closePanel() {
        panel = false
        expanded = false
        if (FizSettings.getString(this, "bubble_mode", "circle") == "edge") {
            lp.width = dp(FizSettings.getInt(this, "edge_thickness", 5))
            lp.height = dp(FizSettings.getInt(this, "edge_length", 100))
            lp.gravity = Gravity.TOP or Gravity.RIGHT
            lp.x = 0
            lp.y = ((resources.displayMetrics.heightPixels - lp.height) / 2).coerceAtLeast(0)
        } else {
            lp.width = dp(FizSettings.getInt(this, "bubble_width", 48))
            lp.height = dp(FizSettings.getInt(this, "bubble_height", 48))
        }
        floating?.invalidate()
        floating?.let { try { wm.updateViewLayout(it, lp) } catch (_: Exception) {} }
    }

    private fun resizePanel() {
        expanded = !expanded
        lp.width = dp(if (expanded) 300 else FizSettings.getInt(this, "panel_width", 270))
        lp.height = dp(if (expanded) 440 else FizSettings.getInt(this, "panel_height", 350))
        clampPosition()
        floating?.let {
            try { wm.updateViewLayout(it, lp) } catch (_: Exception) {}
            it.invalidate()
        }
    }

    private fun clampPosition() {
        val dm = resources.displayMetrics
        lp.x = lp.x.coerceIn(0, (dm.widthPixels - lp.width).coerceAtLeast(0))
        lp.y = lp.y.coerceIn(0, (dm.heightPixels - lp.height).coerceAtLeast(0))
    }

    private fun move(dx: Float, dy: Float) {
        lp.x += dx.roundToInt()
        lp.y += dy.roundToInt()
        clampPosition()
        floating?.let { try { wm.updateViewLayout(it, lp) } catch (_: Exception) {} }
    }

    private fun snapToEdge() {
        if (!FizSettings.getBoolean(this, "snap_edge", true)) return
        val dm = resources.displayMetrics
        val center = lp.x + lp.width / 2
        lp.x = if (center < dm.widthPixels / 2) 0
        else (dm.widthPixels - lp.width).coerceAtLeast(0)
        clampPosition()
        floating?.let { try { wm.updateViewLayout(it, lp) } catch (_: Exception) {} }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                "fizyy_floating", "FIZYY Floating",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun actionPending(action: String, request: Int): PendingIntent {
        val intent = Intent(this, OverlayActionReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            this, request, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
    }

    private fun makeNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "fizyy_floating")
        else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val visibilityAction = if (hidden) ACTION_SHOW else ACTION_HIDE
        val visibilityLabel = if (hidden) "Show Bubble" else "Hide Bubble"

        return builder
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("FIZYY APP")
            .setContentText(if (hidden) "Bubble disembunyikan" else "Floating aktif")
            .setOngoing(true)
            .addAction(0, visibilityLabel, actionPending(visibilityAction, 1))
            .addAction(0, "Stop", actionPending("com.fizyy.app.STOP", 2))
            .build()
    }

    private fun updateNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(41, makeNotification())
    }

    override fun onDestroy() {
        floating?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        floating = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private inner class FloatingView : View(this@OverlayService) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var armed = false
        private var downX = 0f
        private var downY = 0f
        private var lastX = 0f
        private var lastY = 0f
        private var downLocalX = 0f
        private var downLocalY = 0f
        private var dragging = false
        private var edgeSwipeTriggered = false

        private fun settingColor(key: String, fallback: Int) =
            FizSettings.getInt(this@OverlayService, key, fallback)

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.TRANSPARENT)

            if (!panel) {
                val mode = FizSettings.getString(this@OverlayService, "bubble_mode", "circle")
                val color = settingColor("bubble_color", 0xFF171717.toInt())
                val alpha = settingColor("bubble_alpha", 90).coerceIn(0, 100) * 255 / 100
                paint.color = color
                paint.alpha = alpha

                if (mode == "edge") {
                    val thickness = dp(FizSettings.getInt(this@OverlayService, "edge_thickness", 5))
                    val length = dp(FizSettings.getInt(this@OverlayService, "edge_length", 100))
                    val left = ((width - thickness).coerceAtLeast(0) / 2f)
                    val top = ((height - length).coerceAtLeast(0) / 2f)
                    canvas.drawRoundRect(
                        left, top, left + thickness, top + length,
                        thickness / 2f, thickness / 2f, paint
                    )
                } else {
                    val radius = (minOf(width, height) / 2f) *
                        (FizSettings.getInt(this@OverlayService, "bubble_radius", 50) / 50f)
                    canvas.drawRoundRect(
                        0f, 0f, width.toFloat(), height.toFloat(),
                        radius, radius, paint
                    )
                    paint.color = Color.WHITE
                    paint.alpha = 255
                    paint.textSize = dp(20).toFloat()
                    paint.typeface = Typeface.DEFAULT_BOLD
                    val label = if (armed) "›" else "F"
                    canvas.drawText(
                        label,
                        width / 2f - paint.measureText(label) / 2f,
                        height / 2f + dp(7).toFloat(),
                        paint
                    )
                }
                if (armed && mode == "edge") {
                    paint.color = Color.WHITE
                    paint.alpha = 255
                    canvas.drawCircle(width / 2f, height / 2f, dp(3).toFloat(), paint)
                }
                return
            }

            val color = settingColor("panel_color", 0xFF111111.toInt())
            paint.color = color
            paint.alpha = settingColor("panel_alpha", 96).coerceIn(0, 100) * 255 / 100
            val radius = dp(FizSettings.getInt(this@OverlayService, "panel_radius", 22))
            canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), radius.toFloat(), radius.toFloat(), paint)

            paint.alpha = 255
            paint.color = Color.WHITE
            paint.textSize = dp(15).toFloat()
            paint.typeface = Typeface.DEFAULT_BOLD
            canvas.drawText("FIZYY APP", dp(16).toFloat(), dp(31).toFloat(), paint)

            paint.color = Color.LTGRAY
            paint.textSize = dp(9).toFloat()
            canvas.drawText("FLOATING WORKSPACE", dp(16).toFloat(), dp(46).toFloat(), paint)

            paint.color = Color.WHITE
            paint.textSize = dp(19).toFloat()
            canvas.drawText("−", width - dp(91).toFloat(), dp(34).toFloat(), paint)
            canvas.drawText(if (expanded) "▢" else "□", width - dp(59).toFloat(), dp(34).toFloat(), paint)
            canvas.drawText("×", width - dp(26).toFloat(), dp(34).toFloat(), paint)

            paint.color = Color.rgb(40, 40, 40)
            canvas.drawRoundRect(
                dp(12).toFloat(), dp(65).toFloat(),
                width - dp(12).toFloat(), height - dp(15).toFloat(),
                dp(15).toFloat(), dp(15).toFloat(), paint
            )

            paint.color = Color.WHITE
            paint.textSize = dp(20).toFloat()
            canvas.drawText("Welcome", dp(22).toFloat(), dp(100).toFloat(), paint)
            paint.color = Color.GRAY
            paint.textSize = dp(10).toFloat()
            canvas.drawText("Your floating workspace", dp(22).toFloat(), dp(120).toFloat(), paint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            val mode = FizSettings.getString(this@OverlayService, "bubble_mode", "circle")
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    lastX = downX
                    lastY = downY
                    downLocalX = event.x
                    downLocalY = event.y
                    dragging = false
                    edgeSwipeTriggered = false
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    val totalDx = event.rawX - downX
                    val totalDy = event.rawY - downY

                    if (!panel && mode == "edge") {
                        // The edge handle is fixed. A leftward inward swipe opens the shared panel.
                        if (!edgeSwipeTriggered && totalDx < -dp(36) && abs(totalDy) < dp(100)) {
                            edgeSwipeTriggered = true
                            openPanel()
                        }
                        lastX = event.rawX
                        lastY = event.rawY
                        return true
                    }

                    val panelHeaderCanDrag = panel && downLocalY < dp(58) &&
                        downLocalX < width - dp(105)
                    val canDrag = !panel || panelHeaderCanDrag
                    if (canDrag && (abs(totalDx) > dp(5) || abs(totalDy) > dp(5))) {
                        dragging = true
                        move(dx, dy)
                    }
                    lastX = event.rawX
                    lastY = event.rawY
                    return true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (mode == "edge" && !panel) {
                        // No dragging or tap-to-open: edge mode is swipe-only.
                    } else if (dragging) {
                        if (!panel && mode != "edge") {
                            FizSettings.setInt(this@OverlayService, "bubble_x", lp.x)
                            FizSettings.setInt(this@OverlayService, "bubble_y", lp.y)
                            snapToEdge()
                        }
                    } else if (!panel && mode != "edge") {
                        if (FizSettings.getBoolean(this@OverlayService, "confirm_gesture", false)) {
                            if (armed) {
                                armed = false
                                openPanel()
                            } else {
                                armed = true
                                Toast.makeText(this@OverlayService, "Ketuk sekali lagi untuk membuka", Toast.LENGTH_SHORT).show()
                            }
                        } else openPanel()
                        invalidate()
                    } else if (panel && event.action == MotionEvent.ACTION_UP) {
                        val x = event.x
                        val y = event.y
                        if (!dragging && downLocalY < dp(58)) {
                            when {
                                x > width - dp(105) && x < width - dp(65) -> closePanel()
                                x > width - dp(65) && x < width - dp(30) -> resizePanel()
                                x > width - dp(30) -> closePanel()
                            }
                        }
                    }
                    return true
                }
            }
            return true
        }
    }
}
