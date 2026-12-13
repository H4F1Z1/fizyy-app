package com.fizyy.app.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class OverlayActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.fizyy.app.STOP") {
            context.stopService(Intent(context, OverlayService::class.java))
            return
        }

        val serviceIntent = Intent(context, OverlayService::class.java).apply {
            action = intent.action
        }
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}
