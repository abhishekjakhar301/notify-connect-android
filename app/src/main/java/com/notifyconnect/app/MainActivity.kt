
package com.notifyconnect.app

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.widget.*

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(24, 35, 24, 24)
        root.setBackgroundColor(Color.rgb(11, 16, 32))

        val title = TextView(this)
        title.text = "🔔 Notify Connect"
        title.textSize = 27f
        title.setTextColor(Color.rgb(96, 165, 250))
        root.addView(title)

        val subtitle = TextView(this)
        subtitle.text = "Personal Notification Dashboard"
        subtitle.textSize = 14f
        subtitle.setTextColor(Color.LTGRAY)
        root.addView(subtitle)

        val heading = TextView(this)
        heading.text = "\nYOUR DEVICES"
        heading.textSize = 18f
        heading.setTextColor(Color.WHITE)
        root.addView(heading)

        for (i in 1..3) {
            val card = TextView(this)
            card.text = "📱   Mobile $i\n      Not Connected"
            card.textSize = 17f
            card.setTextColor(Color.WHITE)
            card.setPadding(20, 22, 20, 22)
            card.setBackgroundColor(Color.rgb(27, 36, 53))

            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 10, 0, 10)
            root.addView(card, params)
        }

        val button = Button(this)
        button.text = "Notification Settings"
        button.setOnClickListener {
            Toast.makeText(
                this,
                "Settings coming soon",
                Toast.LENGTH_SHORT
            ).show()
        }

        root.addView(button)

        val status = TextView(this)
        status.text = "\nServer: Not Connected\nDemo Version 1.0"
        status.setTextColor(Color.LTGRAY)
        root.addView(status)

        setContentView(root)
    }
}
