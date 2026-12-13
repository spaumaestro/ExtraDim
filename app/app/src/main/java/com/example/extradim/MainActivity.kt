package com.example.extradim

import android.Manifest
import android.app.Activity
import android.app.StatusBarManager
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private class SwitchRow(val root: LinearLayout, val sw: Switch, val subtitle: TextView)
    private class ValueRow(val root: LinearLayout, val value: TextView)

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private lateinit var subtitle: TextView
    private lateinit var dimRow: SwitchRow
    private lateinit var dimSeek: SeekBar
    private lateinit var warmRow: SwitchRow
    private lateinit var warmSeek: SeekBar
    private lateinit var schedRow: SwitchRow
    private lateinit var startRow: ValueRow
    private lateinit var endRow: ValueRow
    private lateinit var overlayRow: SwitchRow
    private var updating = false

    private val adbCmd =
        "adb shell pm grant com.example.extradim android.permission.WRITE_SECURE_SETTINGS"

    // ---------- small UI helpers ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun clr(id: Int) = getColor(id)
    private fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
    private fun fmt(min: Int) = "%02d:%02d".format(min / 60, min % 60)

    private fun label(str: String, size: Float, colorRes: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = str
        t.textSize = size
        t.setTextColor(clr(colorRes))
        if (bold) t.typeface = Typeface.DEFAULT_BOLD
        return t
    }

    private fun section(str: String): TextView {
        val t = label(str, 12f, R.color.text_secondary, true)
        t.letterSpacing = 0.08f
        t.setPadding(dp(8), dp(16), 0, dp(8))
        return t
    }

    private fun card(): LinearLayout {
        val c = LinearLayout(this)
        c.orientation = LinearLayout.VERTICAL
        c.setPadding(dp(18), dp(6), dp(18), dp(6))
        val bg = GradientDrawable()
        bg.setColor(clr(R.color.card))
        bg.cornerRadius = dp(22).toFloat()
        c.background = bg
        return c
    }

    private fun addCard(parent: LinearLayout, card: LinearLayout) {
        val p = lp(MATCH, WRAP)
        p.bottomMargin = dp(12)
        parent.addView(card, p)
    }

    private fun divider(): View {
        val v = View(this)
        v.setBackgroundColor(clr(R.color.divider))
        return v
    }

    private fun styleSwitch(sw: Switch) {
        val states = arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf())
        sw.trackTintList = ColorStateList(states, intArrayOf(clr(R.color.accent), clr(R.color.track_off)))
        sw.thumbTintList = ColorStateList(states, intArrayOf(Color.WHITE, Color.WHITE))
    }

    private fun styleSeek(sb: SeekBar) {
        sb.progressTintList = ColorStateList.valueOf(clr(R.color.accent))
        sb.thumbTintList = ColorStateList.valueOf(clr(R.color.accent))
        sb.progressBackgroundTintList = ColorStateList.valueOf(clr(R.color.track_off))
    }

    private fun button(str: String, primary: Boolean, onClick: () -> Unit): Button {
        val b = Button(this)
        b.text = str
        b.isAllCaps = false
        b.textSize = 15f
        b.stateListAnimator = null
        b.setTextColor(if (primary) Color.WHITE else clr(R.color.accent))
        val fill = if (primary) clr(R.color.accent)
        else (clr(R.color.accent) and 0x00FFFFFF) or 0x26000000
        val bg = GradientDrawable()
        bg.cornerRadius = dp(24).toFloat()
        bg.setColor(fill)
        b.background = bg
        b.setOnClickListener { onClick() }
        return b
    }

    private fun switchRow(title: String, sub: String, onChange: (Boolean) -> Unit): SwitchRow {
        val sw = Switch(this)
        styleSwitch(sw)
        sw.setOnCheckedChangeListener { _, on -> if (!updating) onChange(on) }
        val subView = label(sub, 13f, R.color.text_secondary)
        val texts = LinearLayout(this)
        texts.orientation = LinearLayout.VERTICAL
        texts.addView(label(title, 17f, R.color.text_primary))
        texts.addView(subView)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.HORIZONTAL
        root.gravity = Gravity.CENTER_VERTICAL
        root.setPadding(0, dp(12), 0, dp(12))
        root.addView(texts, lp(0, WRAP, 1f))
        root.addView(sw)
        return SwitchRow(root, sw, subView)
    }

    private fun valueRow(title: String, onClick: () -> Unit): ValueRow {
        val value = label("", 16f, R.color.accent)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.HORIZONTAL
        root.gravity = Gravity.CENTER_VERTICAL
        root.setPadding(0, dp(14), 0, dp(14))
        root.setOnClickListener { onClick() }
        root.addView(label(title, 17f, R.color.text_primary), lp(0, WRAP, 1f))
        root.addView(value)
        return ValueRow(root, value)
    }

    private fun sliderBlock(card: LinearLayout, title: String, onChange: (Int) -> Unit): SeekBar {
        val pct = label("", 14f, R.color.accent, true)
        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.setPadding(0, dp(4), 0, 0)
        head.addView(label(title, 14f, R.color.text_secondary), lp(0, WRAP, 1f))
        head.addView(pct)
        val sb = SeekBar(this)
        sb.max = 100
        styleSeek(sb)
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                pct.text = "$p%"
                if (fromUser) onChange(p)
            }

            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
        card.addView(head, lp(MATCH, WRAP))
        val sp = lp(MATCH, WRAP)
        sp.bottomMargin = dp(10)
        card.addView(sb, sp)
        return sb
    }

    private fun pickTime(initial: Int, onPicked: (Int) -> Unit) {
        TimePickerDialog(
            this,
            { _, h, m -> onPicked(h * 60 + m) },
            initial / 60,
            initial % 60,
            true
        ).show()
    }

    // ---------- screen ----------
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val page = LinearLayout(this)
        page.orientation = LinearLayout.VERTICAL
        page.setPadding(dp(16), dp(24), dp(16), dp(32))

        val title = label("Extra Dim", 34f, R.color.text_primary, true)
        title.setPadding(dp(8), dp(24), dp(8), 0)
        page.addView(title)
        subtitle = label("", 14f, R.color.text_secondary)
        subtitle.setPadding(dp(8), dp(2), dp(8), dp(8))
        page.addView(subtitle)

        // Display
        page.addView(section("DISPLAY"))
        val display = card()
        dimRow = switchRow("Extra dim", "Go below the minimum brightness") { on -> onDimToggle(on) }
        display.addView(dimRow.root)
        dimSeek = sliderBlock(display, "Strength") { DimController.setLevel(this, it) }
        addCard(page, display)

        // Night light
        page.addView(section("NIGHT LIGHT"))
        val night = card()
        warmRow = switchRow("Night light", "Warmer colors, easier on the eyes") { on -> onWarmToggle(on) }
        night.addView(warmRow.root)
        warmSeek = sliderBlock(night, "Warmth") { WarmController.setLevel(this, it) }
        night.addView(divider(), lp(MATCH, 1))
        schedRow = switchRow("Schedule", "") { on ->
            WarmController.setScheduleEnabled(this, on)
            Scheduler.apply(this, false)
            refresh()
        }
        night.addView(schedRow.root)
        startRow = valueRow("Turn on at") {
            pickTime(WarmController.start(this)) { m ->
                WarmController.setStart(this, m)
                Scheduler.apply(this, false)
                refresh()
            }
        }
        night.addView(startRow.root)
        night.addView(divider(), lp(MATCH, 1))
        endRow = valueRow("Turn off at") {
            pickTime(WarmController.end(this)) { m ->
                WarmController.setEnd(this, m)
                Scheduler.apply(this, false)
                refresh()
            }
        }
        night.addView(endRow.root)
        addCard(page, night)

        // Tiles
        page.addView(section("QUICK SETTINGS TILES"))
        val tiles = card()
        tiles.setPadding(dp(18), dp(14), dp(18), dp(14))
        tiles.addView(
            button("Add Extra dim tile", true) {
                addTile(DimTileService::class.java, "Extra dim", R.drawable.ic_dim)
            },
            lp(MATCH, dp(48))
        )
        val tp = lp(MATCH, dp(48))
        tp.topMargin = dp(10)
        tiles.addView(
            button("Add Night light tile", false) {
                addTile(NightTileService::class.java, "Night light", R.drawable.ic_warm)
            },
            tp
        )
        addCard(page, tiles)

        // Setup
        page.addView(section("SETUP"))
        val setup = card()
        setup.setPadding(dp(18), dp(14), dp(18), dp(6))
        setup.addView(label("Option A (best): system mode", 16f, R.color.text_primary, true))
        val aText = label(
            "Covers the whole screen. Run once from a PC with USB debugging on " +
                "(on Xiaomi also enable \"USB debugging (Security settings)\"):\n\n$adbCmd",
            13f, R.color.text_secondary
        )
        aText.setPadding(0, dp(4), 0, 0)
        setup.addView(aText)
        val cp = lp(MATCH, dp(48))
        cp.topMargin = dp(10)
        setup.addView(
            button("Copy ADB command", false) {
                val cm = getSystemService(ClipboardManager::class.java)
                cm.setPrimaryClip(ClipData.newPlainText("adb", adbCmd))
                Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
            },
            cp
        )
        val bTitle = label("Option B: overlay (no PC needed)", 16f, R.color.text_primary, true)
        bTitle.setPadding(0, dp(20), 0, 0)
        setup.addView(bTitle)
        val bText = label(
            "Draws a filter over your apps. The status bar may stay bright.",
            13f, R.color.text_secondary
        )
        bText.setPadding(0, dp(4), 0, 0)
        setup.addView(bText)
        val op = lp(MATCH, dp(48))
        op.topMargin = dp(10)
        setup.addView(
            button("Allow display over other apps", false) {
                startActivity(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                )
            },
            op
        )
        val dp1 = lp(MATCH, 1)
        dp1.topMargin = dp(14)
        setup.addView(divider(), dp1)
        overlayRow = switchRow(
            "Force overlay mode",
            "Use the overlay even when system mode is available"
        ) { on ->
            Modes.setOverlayPreferred(this, on)
            refresh()
        }
        setup.addView(overlayRow.root)
        addCard(page, setup)

        val scroll = ScrollView(this)
        scroll.addView(page)
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun onDimToggle(on: Boolean) {
        if (!DimController.setActive(this, on)) failToast()
        refresh()
    }

    private fun onWarmToggle(on: Boolean) {
        if (!WarmController.setActive(this, on)) failToast()
        refresh()
    }

    private fun failToast() {
        val msg = if (Modes.isUsable(this)) {
            "The system blocked that. Try \"Force overlay mode\"."
        } else {
            "Finish setup first (see Setup)."
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    private fun refresh() {
        updating = true
        subtitle.text = when {
            Modes.useSecure(this) -> "System mode \u00B7 covers the whole screen"
            Modes.useOverlay(this) -> "Overlay mode"
            else -> "Setup needed"
        }
        val usable = Modes.isUsable(this)
        dimRow.sw.isChecked = usable && DimController.isActive(this)
        dimSeek.progress = DimController.level(this)
        warmRow.sw.isChecked = usable && WarmController.isActive(this)
        warmSeek.progress = WarmController.level(this)
        val start = WarmController.start(this)
        val end = WarmController.end(this)
        schedRow.sw.isChecked = WarmController.scheduleEnabled(this)
        schedRow.subtitle.text = "Night light turns on at ${fmt(start)} and off at ${fmt(end)}"
        startRow.value.text = fmt(start)
        endRow.value.text = fmt(end)
        overlayRow.sw.isChecked = Modes.overlayPreferred(this)
        updating = false
    }

    private fun addTile(cls: Class<*>, label: String, iconRes: Int) {
        if (Build.VERSION.SDK_INT >= 33) {
            val sbm = getSystemService(StatusBarManager::class.java)
            sbm.requestAddTileService(
                ComponentName(this, cls),
                label,
                Icon.createWithResource(this, iconRes),
                mainExecutor
            ) { }
        } else {
            Toast.makeText(
                this,
                "Open Quick Settings, tap edit, and drag \"$label\" in.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}
