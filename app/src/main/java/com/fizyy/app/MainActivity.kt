package com.fizyy.app

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import com.fizyy.app.overlay.OverlayService
import com.fizyy.app.settings.FizSettings

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FizSettings.defaults(this)
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildScreen() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(24), dp(22), dp(28))
            setBackgroundColor(Color.rgb(8, 8, 8))
        }
        val scroll = ScrollView(this).apply { addView(page) }

        page.addView(label("FIZYY APP", 28f, Color.WHITE, true))
        page.addView(label("FLOATING WORKSPACE", 11f, Color.GRAY))
        status = label("", 12f, Color.LTGRAY)
        status.setPadding(0, dp(14), 0, dp(8))
        page.addView(status)

        val start = button("START FLOATING")
        start.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
                Toast.makeText(this, "Izinkan tampil di atas aplikasi lain, lalu kembali ke sini.", Toast.LENGTH_LONG).show()
            } else {
                startForegroundService(Intent(this, OverlayService::class.java))
                refreshStatus()
            }
        }
        page.addView(start, params())
        val stop = button("STOP FLOATING")
        stop.setOnClickListener {
            stopService(Intent(this, OverlayService::class.java))
            refreshStatus()
        }
        page.addView(stop, params())

        page.addView(section("TRIGGER MODE"))
        val modes = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        val floating = RadioButton(this).apply { text = "Floating Button"; setTextColor(Color.WHITE); id = 1 }
        val edge = RadioButton(this).apply { text = "Edge Panel"; setTextColor(Color.WHITE); id = 2 }
        modes.addView(floating); modes.addView(edge)
        modes.check(if (FizSettings.getString(this, "bubble_mode", "circle") == "edge") 2 else 1)
        modes.setOnCheckedChangeListener { _, checked ->
            FizSettings.setString(this, "bubble_mode", if (checked == 2) "edge" else "circle")
            refreshOverlay()
        }
        page.addView(modes)

        page.addView(section("FLOATING BUTTON"))
        addSeek(page, "Bubble size", 32, 80, FizSettings.getInt(this, "bubble_width", 48)) {
            FizSettings.setInt(this, "bubble_width", it)
            FizSettings.setInt(this, "bubble_height", it)
        }
        addSeek(page, "Bubble opacity", 20, 100, FizSettings.getInt(this, "bubble_alpha", 90)) {
            FizSettings.setInt(this, "bubble_alpha", it)
        }

        page.addView(section("EDGE HANDLE"))
        addSeek(page, "Handle length", 50, 180, FizSettings.getInt(this, "edge_length", 100)) {
            FizSettings.setInt(this, "edge_length", it)
        }
        addSeek(page, "Handle thickness", 3, 14, FizSettings.getInt(this, "edge_thickness", 6)) {
            FizSettings.setInt(this, "edge_thickness", it)
        }

        page.addView(section("SHARED PANEL"))
        addSeek(page, "Panel width", 210, 340, FizSettings.getInt(this, "panel_width", 270)) {
            FizSettings.setInt(this, "panel_width", it)
        }
        addSeek(page, "Panel height", 240, 520, FizSettings.getInt(this, "panel_height", 350)) {
            FizSettings.setInt(this, "panel_height", it)
        }
        addSeek(page, "Panel opacity", 40, 100, FizSettings.getInt(this, "panel_alpha", 96)) {
            FizSettings.setInt(this, "panel_alpha", it)
        }

        page.addView(section("BEHAVIOR"))
        addSwitch(page, "Snap to screen edge", FizSettings.getBoolean(this, "snap_edge", true)) {
            FizSettings.setBoolean(this, "snap_edge", it)
        }
        addSwitch(page, "Confirm before opening panel", FizSettings.getBoolean(this, "confirm_gesture", false)) {
            FizSettings.setBoolean(this, "confirm_gesture", it)
        }
        val apply = button("APPLY SETTINGS")
        apply.setOnClickListener { refreshOverlay(); Toast.makeText(this, "Pengaturan diterapkan", Toast.LENGTH_SHORT).show() }
        page.addView(apply, params())
        setContentView(scroll)
        refreshStatus()
    }

    private fun refreshOverlay() {
        if (Settings.canDrawOverlays(this) &&
            FizSettings.getBoolean(this, "service_running", false)) {
            val i = Intent(this, OverlayService::class.java).setAction(OverlayService.ACTION_REFRESH)
            startForegroundService(i)
        }
    }

    private fun refreshStatus() {
        val mode = if (FizSettings.getString(this, "bubble_mode", "circle") == "edge") "EDGE PANEL" else "FLOATING BUTTON"
        status.text = "MODE: $mode   •   OVERLAY: ${if (Settings.canDrawOverlays(this)) "PERMISSION READY" else "PERMISSION REQUIRED"}"
    }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun section(text: String) = label(text, 12f, Color.GRAY, true).apply {
        setPadding(0, dp(24), 0, dp(8))
    }

    private fun button(text: String) = Button(this).apply {
        this.text = text; textSize = 12f; setTextColor(Color.WHITE)
        setBackgroundColor(Color.rgb(36, 36, 36)); isAllCaps = false
    }

    private fun params() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(8) }

    private fun addSeek(parent: LinearLayout, title: String, min: Int, max: Int, initial: Int, save: (Int) -> Unit) {
        val caption = label("$title: $initial", 12f, Color.LTGRAY)
        parent.addView(caption)
        val seek = SeekBar(this).apply {
            this.max = max - min
            progress = (initial - min).coerceIn(0, this.max)
        }
        seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, user: Boolean) {
                val value = p + min
                caption.text = "$title: $value"
                if (user) save(value)
            }
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) { refreshOverlay() }
        })
        parent.addView(seek)
    }

    private fun addSwitch(parent: LinearLayout, title: String, initial: Boolean, save: (Boolean) -> Unit) {
        val sw = Switch(this).apply {
            text = title; setTextColor(Color.WHITE); isChecked = initial
            setOnCheckedChangeListener { _, checked -> save(checked) }
        }
        parent.addView(sw)
    }
}
