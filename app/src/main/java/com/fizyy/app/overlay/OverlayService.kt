package com.fizyy.app.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.roundToInt

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private var overlay: FloatingView? = null
    private lateinit var params: WindowManager.LayoutParams

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        startForeground(41, notification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (overlay == null) showBubble()
        return START_STICKY
    }

    private fun showBubble() {
        val view = FloatingView()
        overlay = view
        params = WindowManager.LayoutParams(
            dp(66), dp(66),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(18)
            y = dp(220)
        }
        try {
            wm.addView(view, params)
        } catch (_: Exception) {
            overlay = null
            stopSelf()
        }
    }

    private fun resize(width: Int, height: Int) {
        overlay?.let {
            params.width = dp(width)
            params.height = dp(height)
            try { wm.updateViewLayout(it, params) } catch (_: Exception) {}
            it.invalidate()
        }
    }

    private fun move(dx: Float, dy: Float) {
        params.x += dx.roundToInt()
        params.y += dy.roundToInt()
        overlay?.let {
            try { wm.updateViewLayout(it, params) } catch (_: Exception) {}
        }
    }

    private fun dp(value: Int) =
        (value * resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        overlay?.let {
            try { wm.removeView(it) } catch (_: Exception) {}
        }
        overlay = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "fizyy_floating",
                "FIZYY Floating",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }
    }

    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, "fizyy_floating")
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setContentTitle("FIZYY APP aktif")
            .setContentText("Floating bubble sedang berjalan")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .build()
    }

    private inner class FloatingView : View(this@OverlayService) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var panel = false
        private var expanded = false
        private var downX = 0f
        private var downY = 0f
        private var lastX = 0f
        private var lastY = 0f
        private var dragging = false

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.TRANSPARENT)

            if (!panel) {
                paint.color = Color.rgb(23, 23, 23)
                canvas.drawCircle(width / 2f, height / 2f, width * 0.48f, paint)
                paint.color = Color.rgb(48, 48, 48)
                canvas.drawCircle(width / 2f, height / 2f, width * 0.39f, paint)
                drawTextCentered(canvas, "F", width / 2f, height / 2f + dp(10), dp(29), Color.WHITE)
                return
            }

            paint.color = Color.rgb(17, 17, 17)
            canvas.drawRoundRect(
                RectF(0f, 0f, width.toFloat(), height.toFloat()),
                dp(23).toFloat(), dp(23).toFloat(), paint
            )

            drawText(canvas, "FIZYY APP", dp(17).toFloat(), dp(34).toFloat(), dp(16), Color.WHITE)
            drawText(canvas, "FLOATING PANEL", dp(17).toFloat(), dp(51).toFloat(), dp(9), Color.GRAY)
            drawText(canvas, "—", width - dp(91).toFloat(), dp(37).toFloat(), dp(20), Color.WHITE)
            drawText(canvas, if (expanded) "▢" else "□", width - dp(60).toFloat(), dp(37).toFloat(), dp(18), Color.WHITE)
            drawText(canvas, "×", width - dp(27).toFloat(), dp(37).toFloat(), dp(21), Color.WHITE)

            drawText(canvas, "Welcome", dp(17).toFloat(), dp(95).toFloat(), dp(24), Color.WHITE)
            drawText(canvas, "Floating workspace", dp(17).toFloat(), dp(116).toFloat(), dp(12), Color.GRAY)

            paint.color = Color.rgb(28, 28, 28)
            canvas.drawRoundRect(
                RectF(dp(12).toFloat(), dp(137).toFloat(), width - dp(12).toFloat(), height - dp(45).toFloat()),
                dp(17).toFloat(), dp(17).toFloat(), paint
            )
            drawTextCentered(canvas, "F", width / 2f, height / 2f, dp(45), Color.WHITE)
            drawTextCentered(canvas, "TOOLS COMING LATER", width / 2f, height / 2f + dp(35), dp(10), Color.GRAY)
            drawText(canvas, "Drag the top bar to move", dp(17).toFloat(), height - dp(17).toFloat(), dp(10), Color.GRAY)
        }

        private fun drawText(
            canvas: Canvas, text: String, x: Float, y: Float, size: Int, color: Int
        ) {
            paint.color = color
            paint.textSize = size.toFloat()
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            canvas.drawText(text, x, y, paint)
        }

        private fun drawTextCentered(
            canvas: Canvas, text: String, x: Float, y: Float, size: Int, color: Int
        ) {
            paint.color = color
            paint.textSize = size.toFloat()
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            canvas.drawText(text, x - paint.measureText(text) / 2f, y, paint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    lastX = event.rawX
                    lastY = event.rawY
                    dragging = false
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    if (kotlin.math.abs(event.rawX - downX) > dp(5) ||
                        kotlin.math.abs(event.rawY - downY) > dp(5)
                    ) dragging = true

                    if (dragging && (!panel || downY - params.y < dp(65))) {
                        move(dx, dy)
                    }
                    lastX = event.rawX
                    lastY = event.rawY
                    return true
                }

                MotionEvent.ACTION_UP -> {
                    if (!dragging) {
                        if (!panel) {
                            panel = true
                            expanded = false
                            resize(280, 360)
                        } else {
                            val x = event.x
                            val y = event.y
                            when {
                                y < dp(65) && x > width - dp(105) && x < width - dp(65) -> {
                                    panel = false
                                    resize(66, 66)
                                }
                                y < dp(65) && x > width - dp(65) && x < width - dp(30) -> {
                                    expanded = !expanded
                                    resize( if (expanded) 310 else 280, if (expanded) 460 else 360 )
                                }
                                y < dp(65) && x > width - dp(30) -> {
                                    panel = false
                                    resize(66, 66)
                                }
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
