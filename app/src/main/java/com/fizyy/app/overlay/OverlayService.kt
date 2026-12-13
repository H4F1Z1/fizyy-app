package com.fizyy.app.overlay

import android.app.*
import android.content.*
import android.graphics.*
import android.os.*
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
        const val ACTION_REFRESH = "com.fizyy.app.REFRESH"
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        FizSettings.defaults(this)
        FizSettings.setBoolean(this, "service_running", true)
        createNotificationChannel()
        startForeground(41, makeNotification())
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_HIDE -> hideBubble()
            ACTION_SHOW -> showBubble()
            ACTION_TOGGLE -> if (hidden || floating == null) showBubble() else hideBubble()
            ACTION_REFRESH -> {
                if (floating != null) {
                    try { wm.removeView(floating) } catch (_: Exception) {}
                    floating = null
                }
                showBubble()
            }
            else -> if (floating == null) showBubble()
        }
        return START_STICKY
    }

    private fun isEdge() = FizSettings.getString(this, "bubble_mode", "circle") == "edge"

    private fun showBubble() {
        hidden = false
        if (floating == null) {
            panel = false
            val edge = isEdge()
            val w = if (edge) dp(FizSettings.getInt(this, "edge_thickness", 6)) else dp(FizSettings.getInt(this, "bubble_width", 48))
            val h = if (edge) dp(FizSettings.getInt(this, "edge_length", 100)) else dp(FizSettings.getInt(this, "bubble_height", 48))
            val view = FloatingView()
            floating = view
            val dm = resources.displayMetrics
            val side = FizSettings.getInt(this, "edge_side", 0)
            lp = WindowManager.LayoutParams(
                w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = if (edge && side == 1) (dm.widthPixels - w).coerceAtLeast(0)
                    else if (edge) 0 else FizSettings.getInt(this@OverlayService, "bubble_x", dp(16))
                y = if (edge) (FizSettings.getInt(this@OverlayService, "edge_y", dp(220)) - h / 2).coerceIn(0, (dm.heightPixels-h).coerceAtLeast(0))
                    else FizSettings.getInt(this@OverlayService, "bubble_y", dp(220))
            }
            try { wm.addView(view, lp) } catch (_: Exception) { floating = null; stopSelf() }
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
        val dm = resources.displayMetrics
        lp.width = dp(FizSettings.getInt(this, "panel_width", 270))
        lp.height = dp(FizSettings.getInt(this, "panel_height", 350))
        if (isEdge()) {
            lp.x = if (FizSettings.getInt(this, "edge_side", 0) == 1) (dm.widthPixels - lp.width).coerceAtLeast(0) else 0
        }
        clampPosition()
        floating?.let { try { wm.updateViewLayout(it, lp); it.invalidate() } catch (_: Exception) {} }
    }

    private fun closePanel() {
        panel = false
        expanded = false
        val edge = isEdge()
        lp.width = dp(if (edge) FizSettings.getInt(this, "edge_thickness", 6) else FizSettings.getInt(this, "bubble_width", 48))
        lp.height = dp(if (edge) FizSettings.getInt(this, "edge_length", 100) else FizSettings.getInt(this, "bubble_height", 48))
        if (edge) {
            val dm = resources.displayMetrics
            lp.x = if (FizSettings.getInt(this, "edge_side", 0) == 1) (dm.widthPixels-lp.width).coerceAtLeast(0) else 0
            lp.y = (FizSettings.getInt(this, "edge_y", dp(220)) - lp.height/2).coerceIn(0, (dm.heightPixels-lp.height).coerceAtLeast(0))
        } else {
            lp.x = FizSettings.getInt(this, "bubble_x", dp(16))
            lp.y = FizSettings.getInt(this, "bubble_y", dp(220))
        }
        floating?.let { try { wm.updateViewLayout(it, lp); it.invalidate() } catch (_: Exception) {} }
    }

    private fun resizePanel() {
        expanded = !expanded
        lp.width = dp(if (expanded) 320 else FizSettings.getInt(this, "panel_width", 270))
        lp.height = dp(if (expanded) 500 else FizSettings.getInt(this, "panel_height", 350))
        clampPosition()
        floating?.let { try { wm.updateViewLayout(it, lp); it.invalidate() } catch (_: Exception) {} }
    }

    private fun clampPosition() {
        val dm = resources.displayMetrics
        lp.x = lp.x.coerceIn(0, (dm.widthPixels-lp.width).coerceAtLeast(0))
        lp.y = lp.y.coerceIn(0, (dm.heightPixels-lp.height).coerceAtLeast(0))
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
        lp.x = if (lp.x + lp.width/2 < dm.widthPixels/2) 0 else (dm.widthPixels-lp.width).coerceAtLeast(0)
        floating?.let { try { wm.updateViewLayout(it, lp) } catch (_: Exception) {} }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("fizyy_floating", "FIZYY Floating", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun actionPending(action: String, request: Int): PendingIntent {
        val intent = Intent(this, OverlayActionReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(this, request, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0))
    }

    private fun makeNotification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "fizyy_floating")
            else @Suppress("DEPRECATION") Notification.Builder(this)
        val visibilityAction = if (hidden) ACTION_SHOW else ACTION_HIDE
        return builder.setSmallIcon(android.R.drawable.ic_menu_view)
            .setContentTitle("FIZYY APP")
            .setContentText(if (hidden) "Floating disembunyikan" else "Floating aktif")
            .setOngoing(true)
            .addAction(0, if (hidden) "Show" else "Hide", actionPending(visibilityAction, 1))
            .addAction(0, "Stop", actionPending("com.fizyy.app.STOP", 2)).build()
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(41, makeNotification())
    }

    override fun onDestroy() {
        floating?.let { try { wm.removeView(it) } catch (_: Exception) {} }
        floating = null
        FizSettings.setBoolean(this, "service_running", false)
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
        private var dragging = false

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawColor(Color.TRANSPARENT)
            if (!panel) {
                val edge = isEdge()
                paint.color = FizSettings.getInt(this@OverlayService, "bubble_color", 0xFF171717.toInt())
                paint.alpha = FizSettings.getInt(this@OverlayService, "bubble_alpha", 90).coerceIn(0,100)*255/100
                if (edge) {
                    val inset = dp(1).toFloat()
                    canvas.drawRoundRect(inset, 0f, width-inset, height.toFloat(), width/2f, width/2f, paint)
                } else {
                    val radius = minOf(width,height)/2f * (FizSettings.getInt(this@OverlayService,"bubble_radius",50)/50f)
                    canvas.drawRoundRect(0f,0f,width.toFloat(),height.toFloat(),radius,radius,paint)
                    paint.color = Color.WHITE; paint.alpha = 255; paint.textSize = dp(20).toFloat()
                    paint.typeface = Typeface.DEFAULT_BOLD
                    val t = if (armed) "›" else "F"
                    canvas.drawText(t,width/2f-paint.measureText(t)/2f,height/2f+dp(7),paint)
                }
                return
            }

            paint.color = FizSettings.getInt(this@OverlayService, "panel_color", 0xFF111111.toInt())
            paint.alpha = FizSettings.getInt(this@OverlayService, "panel_alpha", 96).coerceIn(0,100)*255/100
            val radius = dp(FizSettings.getInt(this@OverlayService, "panel_radius", 22))
            canvas.drawRoundRect(0f,0f,width.toFloat(),height.toFloat(),radius.toFloat(),radius.toFloat(),paint)
            paint.alpha = 255; paint.color = Color.WHITE; paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = dp(15).toFloat()
            canvas.drawText("FIZYY APP",dp(16).toFloat(),dp(31).toFloat(),paint)
            paint.color = Color.LTGRAY; paint.textSize = dp(9).toFloat()
            canvas.drawText("FLOATING WORKSPACE",dp(16).toFloat(),dp(46).toFloat(),paint)
            paint.color = Color.WHITE; paint.textSize = dp(19).toFloat()
            canvas.drawText("−",width-dp(91).toFloat(),dp(34).toFloat(),paint)
            canvas.drawText(if (expanded) "▢" else "□",width-dp(59).toFloat(),dp(34).toFloat(),paint)
            canvas.drawText("×",width-dp(26).toFloat(),dp(34).toFloat(),paint)

            paint.color = Color.rgb(35,35,35)
            canvas.drawRoundRect(dp(12).toFloat(),dp(65).toFloat(),width-dp(12).toFloat(),height-dp(14).toFloat(),dp(15).toFloat(),dp(15).toFloat(),paint)
            paint.color = Color.WHITE; paint.textSize = dp(18).toFloat()
            canvas.drawText("Shortcut workspace",dp(22).toFloat(),dp(101).toFloat(),paint)
            paint.color = Color.GRAY; paint.textSize = dp(10).toFloat()
            canvas.drawText("Panel bersama • ${if (isEdge()) "Edge Panel" else "Floating Button"}",dp(22).toFloat(),dp(121).toFloat(),paint)
            paint.color = Color.DKGRAY
            val labels = listOf("Home", "Back", "Recent apps", "Settings")
            labels.forEachIndexed { i, text ->
                val top = dp(145 + i*43).toFloat()
                canvas.drawRoundRect(dp(18).toFloat(),top,width-dp(18).toFloat(),top+dp(34),dp(9).toFloat(),dp(9).toFloat(),paint)
                paint.color = Color.LTGRAY; paint.textSize = dp(12).toFloat()
                canvas.drawText(text,dp(30).toFloat(),top+dp(22),paint)
                paint.color = Color.DKGRAY
            }
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX=event.rawX; downY=event.rawY; lastX=downX; lastY=downY; dragging=false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx=event.rawX-lastX; val dy=event.rawY-lastY
                    if (abs(event.rawX-downX)>dp(5) || abs(event.rawY-downY)>dp(5)) dragging=true
                    if (dragging && (!panel || downY < dp(58))) move(dx,dy)
                    lastX=event.rawX; lastY=event.rawY
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (!panel && isEdge()) {
                        val delta = event.rawX-downX
                        val fromLeft = FizSettings.getInt(this@OverlayService,"edge_side",0)==0
                        if (dragging && abs(event.rawY-downY)>dp(12) && abs(delta)<dp(35)) {
                            FizSettings.setInt(this@OverlayService,"edge_y",(lp.y+lp.height/2))
                        } else if (!dragging && abs(delta)>dp(35) && ((fromLeft && delta>0)||(!fromLeft && delta<0))) {
                            openPanel()
                        } else if (dragging) {
                            FizSettings.setInt(this@OverlayService,"edge_y",lp.y+lp.height/2)
                        }
                    } else if (!panel) {
                        if (dragging) {
                            FizSettings.setInt(this@OverlayService,"bubble_x",lp.x)
                            FizSettings.setInt(this@OverlayService,"bubble_y",lp.y)
                            snapToEdge()
                        } else if (FizSettings.getBoolean(this@OverlayService,"confirm_gesture",false)) {
                            if (armed) { armed=false; openPanel() }
                            else { armed=true; Toast.makeText(this@OverlayService,"Ketuk sekali lagi untuk membuka",Toast.LENGTH_SHORT).show() }
                        } else openPanel()
                        invalidate()
                    } else if (!dragging) {
                        val x=event.x; val y=event.y
                        if (y<dp(58)) when {
                            x>width-dp(105) && x<width-dp(65) -> closePanel()
                            x>width-dp(65) && x<width-dp(30) -> resizePanel()
                            x>width-dp(30) -> closePanel()
                        }
                    }
                    return true
                }
            }
            return true
        }
    }
}
