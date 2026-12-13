package com.fizyy.app.settings

import android.content.Context

object FizSettings {
    private const val PREF = "fizyy_preferences"

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun getInt(context: Context, key: String, default: Int) =
        prefs(context).getInt(key, default)

    fun getFloat(context: Context, key: String, default: Float) =
        prefs(context).getFloat(key, default)

    fun getString(context: Context, key: String, default: String) =
        prefs(context).getString(key, default) ?: default

    fun getBoolean(context: Context, key: String, default: Boolean) =
        prefs(context).getBoolean(key, default)

    fun setInt(context: Context, key: String, value: Int) {
        prefs(context).edit().putInt(key, value).apply()
    }

    fun setFloat(context: Context, key: String, value: Float) {
        prefs(context).edit().putFloat(key, value).apply()
    }

    fun setString(context: Context, key: String, value: String) {
        prefs(context).edit().putString(key, value).apply()
    }

    fun setBoolean(context: Context, key: String, value: Boolean) {
        prefs(context).edit().putBoolean(key, value).apply()
    }

    fun defaults(context: Context) {
        val p = prefs(context)
        val edit = p.edit()
        if (!p.contains("initialized")) {
            edit.putBoolean("initialized", true)
                .putString("bubble_mode", "circle")
                .putInt("bubble_width", 48)
                .putInt("bubble_height", 48)
                .putInt("edge_length", 100)
                .putInt("edge_thickness", 6)
                .putInt("bubble_alpha", 90)
                .putInt("bubble_color", 0xFF171717.toInt())
                .putInt("bubble_radius", 50)
                .putInt("panel_width", 270)
                .putInt("panel_height", 350)
                .putInt("panel_alpha", 96)
                .putInt("panel_radius", 22)
                .putInt("panel_color", 0xFF111111.toInt())
                .putBoolean("confirm_gesture", false)
                .putBoolean("snap_edge", true)
                .putBoolean("bubble_visible", true)
                .putInt("edge_side", 0)
                .putInt("edge_y", 420)
        }
        if (!p.contains("confirm_default_v2")) {
            edit.putBoolean("confirm_gesture", false)
                .putBoolean("confirm_default_v2", true)
        }
        edit.apply()
    }
}
