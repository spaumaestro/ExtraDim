package com.example.extradim

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED &&
            DimController.useOverlay(context) &&
            DimController.isActive(context)
        ) {
            DimController.setActive(context, true)
        }
    }
}
