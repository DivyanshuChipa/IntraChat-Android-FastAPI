package com.example.intra

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val settingsManager = SettingsManager(context)
            if (settingsManager.isBackgroundServiceEnabled()) {
                Log.d("BootReceiver", "🚀 Boot completed & Keep Intra Running is ON -> Starting IntraBackgroundService")
                val serviceIntent = Intent(context, IntraBackgroundService::class.java)
                ContextCompat.startForegroundService(context, serviceIntent)
            } else {
                Log.d("BootReceiver", "⏸️ Boot completed but Keep Intra Running is OFF -> Skipping")
            }
        }
    }
}
