package com.notifyconnect.app

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var accessText: TextView
    private lateinit var syncText: TextView
    private lateinit var root: LinearLayout

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 2000L)
        }
    }

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val bg = Color.rgb(11, 16, 32)
        val card = Color.rgb(27, 36, 53)
        val blue = Color.rgb(37, 99, 235)
        val grey = Color.rgb(51, 65, 85)

        val scroll = ScrollView(this)
        scroll.setBackgroundColor(bg)

        root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(24, 80, 24, 24)
        scroll.addView(root)

        // Keep everything below the status bar and above the navigation bar.
        scroll.setOnApplyWindowInsetsListener { _, insets ->
            root.setPadding(
                24,
                insets.systemWindowInsetTop + 24,
                24,
                insets.systemWindowInsetBottom + 24
            )
            insets
        }

        val title = TextView(this)
        title.text = "🔔 Notify Connect"
        title.textSize = 27f
        title.setTextColor(Color.rgb(96, 165, 250))
        root.addView(title)

        val subtitle = TextView(this)
        subtitle.text = "Your phone's notifications, on your laptop"
        subtitle.textSize = 14f
        subtitle.setTextColor(Color.LTGRAY)
        root.addView(subtitle)

        // ---- This phone ----
        root.addView(heading("THIS PHONE"))

        val nameBox = EditText(this)
        nameBox.setText(Prefs.device(this))
        nameBox.setTextColor(Color.WHITE)
        nameBox.setHintTextColor(Color.GRAY)
        nameBox.hint = "Phone name (for example: Redmi)"
        nameBox.setBackgroundColor(card)
        nameBox.setPadding(20, 22, 20, 22)
        root.addView(nameBox, spaced())

        root.addView(
            makeButton("Save phone name", grey) {
                val name = nameBox.text.toString().trim()
                if (name.isEmpty()) {
                    toast("Please type a name")
                } else {
                    Prefs.setDevice(this, name)
                    toast("Saved: $name")
                }
            },
            spaced()
        )

        accessText = TextView(this)
        accessText.textSize = 16f
        accessText.setPadding(0, 16, 0, 8)
        root.addView(accessText)

        root.addView(
            makeButton("Open notification access", blue) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            },
            spaced()
        )

        val sync = Switch(this)
        sync.text = "Send notifications to laptop"
        sync.setTextColor(Color.WHITE)
        sync.textSize = 16f
        sync.setPadding(0, 16, 0, 16)
        sync.isChecked = Prefs.enabled(this)
        sync.setOnCheckedChangeListener { _, checked -> Prefs.setEnabled(this, checked) }
        root.addView(sync)

        syncText = TextView(this)
        syncText.setTextColor(Color.LTGRAY)
        syncText.setPadding(0, 0, 0, 8)
        root.addView(syncText)

        root.addView(
            makeButton("Send test message", blue) {
                Sync.sendTest(this)
                toast("Sending... check the laptop")
            },
            spaced()
        )

        // ---- Laptop and other phones ----
        root.addView(heading("LAPTOP AND OTHER PHONES"))

        root.addView(
            makeButton("Copy laptop link", grey) {
                copy(Prefs.dashboardLink(this))
                toast("Link copied. Open it in the laptop browser")
            },
            spaced()
        )

        root.addView(
            makeButton("Copy pairing code (for other phones)", grey) {
                copy(Prefs.pairingCode(this))
                toast("Pairing code copied")
            },
            spaced()
        )

        root.addView(
            makeButton("Paste pairing code from another phone", grey) { pastePairing() },
            spaced()
        )

        // ---- Help ----
        root.addView(heading("KEEP IT RUNNING"))

        root.addView(
            makeButton("Battery settings", grey) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            },
            spaced()
        )

        val note = TextView(this)
        note.text = "\nTip: set Notify Connect to \"No restrictions\" in battery " +
            "settings so Android does not pause it.\n\n" +
            "Relay: ntfy.sh (free). Every notification is encrypted on this " +
            "phone, and only your laptop can read it.\n\nVersion 2.0"
        note.textSize = 13f
        note.setTextColor(Color.LTGRAY)
        root.addView(note)

        setContentView(scroll)
        scroll.requestApplyInsets()
    }

    override fun onResume() {
        super.onResume()
        ticker.run()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(ticker)
    }

    private fun refresh() {
        val enabled = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
        val on = enabled != null && enabled.contains(packageName)
        if (on) {
            accessText.text = "Notification access: ON ✅"
            accessText.setTextColor(Color.rgb(74, 222, 128))
        } else {
            accessText.text = "Notification access: OFF ❌  (tap the blue button and turn it on)"
            accessText.setTextColor(Color.rgb(248, 113, 113))
        }
        syncText.text = Sync.lastStatus + "  ·  sent: " + Sync.sentCount
    }

    private fun pastePairing() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = cm.primaryClip
        var text = ""
        if (clip != null && clip.itemCount > 0) {
            text = clip.getItemAt(0).coerceToText(this).toString()
        }
        if (Prefs.applyPairing(this, text)) {
            toast("Paired! This phone now uses the same group")
        } else {
            toast("No pairing code found. Copy it on the other phone first")
        }
    }

    private fun copy(text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("Notify Connect", text))
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private fun heading(label: String): TextView {
        val view = TextView(this)
        view.text = "\n$label"
        view.textSize = 14f
        view.setTextColor(Color.rgb(148, 163, 184))
        return view
    }

    private fun spaced(): LinearLayout.LayoutParams {
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(0, 8, 0, 8)
        return params
    }

    private fun makeButton(label: String, color: Int, action: () -> Unit): Button {
        val button = Button(this)
        button.text = label
        button.setTextColor(Color.WHITE)
        button.setBackgroundColor(color)
        button.setOnClickListener { action() }
        return button
    }
}