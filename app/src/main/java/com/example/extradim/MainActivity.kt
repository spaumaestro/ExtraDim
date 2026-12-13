package com.example.extradim

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var toggle: Switch
    private lateinit var seek: SeekBar
    private lateinit var overlaySwitch: Switch
    private var updating = false

    private val adbCmd =
        "adb shell pm grant com.example.extradim android.permission.WRITE_SECURE_SETTINGS"

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun button(label: String, onClick: () -> Unit) = Button(this).apply {
        text = label
        setOnClickListener { onClick() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(48), dp(20), dp(24))
        }
        col.addView(TextView(this).apply { text = "Extra Dim"; textSize = 28f })

        status = TextView(this).apply {
            textSize = 14f
            setPadding(0, dp(8), 0, dp(16))
        }
        col.addView(status)

        toggle = Switch(this).apply {
            text = "Extra dim"
            textSize = 18f
            setOnCheckedChangeListener { _, on -> if (!updating) onToggle(on) }
        }
        col.addView(toggle)

        col.addView(TextView(this).apply { text = "Intensity"; setPadding(0, dp(16), 0, 0) })
        seek = SeekBar(this).apply {
            max = 100
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) DimController.setLevel(this@MainActivity, p)
                }

                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        col.addView(seek)

        col.addView(button("Add Quick Settings tile") { addTile() })

        col.addView(TextView(this).apply {
            text = "Setup (choose one)"
            textSize = 18f
            setPadding(0, dp(24), 0, dp(4))
        })
        col.addView(TextView(this).apply {
            text = "A) Best: real system dimming. Connect the phone to a PC with USB debugging " +
                "(and \"USB debugging (Security settings)\" on Xiaomi) and run:\n\n$adbCmd"
        })
        col.addView(button("Copy ADB command") {
            val cm = getSystemService(ClipboardManager::class.java)
            cm.setPrimaryClip(ClipData.newPlainText("adb", adbCmd))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        })
        col.addView(TextView(this).apply {
            text = "B) No PC: use an overlay (dims the app area; status bar may stay bright)."
            setPadding(0, dp(12), 0, 0)
        })
        col.addView(button("Grant \"Display over other apps\"") {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        })

        overlaySwitch = Switch(this).apply {
            text = "Force overlay mode"
            setPadding(0, dp(16), 0, 0)
            setOnCheckedChangeListener { _, v ->
                if (!updating) {
                    DimController.setOverlayPreferred(this@MainActivity, v)
                    refresh()
                }
            }
        }
        col.addView(overlaySwitch)

        setContentView(ScrollView(this).apply { addView(col) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun onToggle(on: Boolean) {
        if (!DimController.setActive(this, on)) {
            Toast.makeText(this, "Finish setup first (see below)", Toast.LENGTH_LONG).show()
        }
        refresh()
    }

    private fun refresh() {
        updating = true
        status.text = when {
            DimController.useSecure(this) -> "Mode: system extra dim (full screen)"
            DimController.useOverlay(this) -> "Mode: overlay"
            else -> "Setup needed: grant one of the permissions below."
        }
        toggle.isChecked = DimController.isUsable(this) && DimController.isActive(this)
        seek.progress = DimController.level(this)
        overlaySwitch.isChecked = DimController.overlayPreferred(this)
        updating = false
    }

    private fun addTile() {
        if (Build.VERSION.SDK_INT >= 33) {
            val sbm = getSystemService(StatusBarManager::class.java)
            sbm.requestAddTileService(
                ComponentName(this, DimTileService::class.java),
                getString(R.string.tile_label),
                Icon.createWithResource(this, R.drawable.ic_dim),
                mainExecutor
            ) { }
        } else {
            Toast.makeText(
                this,
                "Open Quick Settings, tap edit, and drag \"Extra dim\" in.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
