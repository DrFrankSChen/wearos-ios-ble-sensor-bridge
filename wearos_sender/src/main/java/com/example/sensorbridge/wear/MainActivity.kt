package com.example.sensorbridge.wear

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!requestBluetoothPermissionsIfNeeded()) {
            startSenderService()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 10 && grantResults.all { it == PackageManager.PERMISSION_GRANTED }) {
            startSenderService()
        }
        finish()
    }

    private fun requestBluetoothPermissionsIfNeeded(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val required = arrayOf(
            Manifest.permission.BLUETOOTH_ADVERTISE,
            Manifest.permission.BLUETOOTH_CONNECT
        ).filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

        if (required.isNotEmpty()) {
            requestPermissions(required.toTypedArray(), 10)
            return true
        }
        return false
    }

    private fun startSenderService() {
        startForegroundService(Intent(this, SensorStreamingService::class.java))
        finish()
    }
}
