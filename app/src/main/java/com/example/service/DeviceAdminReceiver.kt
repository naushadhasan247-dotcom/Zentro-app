package com.example.service

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * DeviceAdminReceiver implementation to support hard device lock via DevicePolicyManager.lockNow()
 */
class ZentroDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Toast.makeText(context, "Zentro 4K Emergency Panic Lockdown Provisioned", Toast.LENGTH_SHORT).show()
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Toast.makeText(context, "Zentro Panic Lockdown Disabled", Toast.LENGTH_SHORT).show()
    }
}
