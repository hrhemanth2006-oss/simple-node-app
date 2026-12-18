package com.simpleapp.nativeapp

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            setBackgroundColor(Color.rgb(15, 23, 42))
        }

        val title = TextView(this).apply {
            text = "Simple Node App"
            textSize = 28f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val message = TextView(this).apply {
            text = "Hello, World!"
            textSize = 22f
            setTextColor(Color.rgb(34, 211, 238))
            gravity = Gravity.CENTER
            setPadding(0, 32, 0, 32)
        }

        val status = TextView(this).apply {
            text = "App status: Ready"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }

        val healthButton = Button(this).apply {
            text = "Check App Health"
            setOnClickListener {
                status.text = "App status: HEALTHY"
            }
        }

        layout.addView(title)
        layout.addView(message)
        layout.addView(healthButton)
        layout.addView(status)

        setContentView(layout)
    }
}
