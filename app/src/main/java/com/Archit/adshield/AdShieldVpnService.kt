package com.Archit.adshield
import android.content.Intent
import android.net.VpnService
import android.util.Log

class AdShieldVpnService : VpnService() {

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "Service started")
        return START_STICKY
    }

    override fun onDestroy() {
        Log.d(TAG, "Service destroyed")
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AdShieldVpn"
    }
}