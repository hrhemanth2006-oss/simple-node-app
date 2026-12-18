package com.simpleapp.nativeapp

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()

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
            text = "Backend: Not checked"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 20, 0, 20)
        }

        val healthButton = Button(this).apply {
            text = "Check Backend Health"

            setOnClickListener {
                isEnabled = false
                status.text = "Backend: Checking..."

                executor.execute {
                    var connection: HttpURLConnection? = null

                    val result = try {
                        connection = URL(
                            "http://127.0.0.1:3100/health"
                        ).openConnection() as HttpURLConnection

                        connection.requestMethod = "GET"
                        connection.connectTimeout = 5000
                        connection.readTimeout = 5000

                        val responseCode = connection.responseCode

                        if (responseCode == 200) {
                            val response = connection.inputStream
                                .bufferedReader()
                                .use { it.readText() }

                            if (response.contains("\"status\":\"ok\"")) {
                                "Backend: CONNECTED"
                            } else {
                                "Backend: Unexpected response"
                            }
                        } else {
                            "Backend: HTTP $responseCode"
                        }
                    } catch (e: Exception) {
                        "Backend: DISCONNECTED"
                    } finally {
                        connection?.disconnect()
                    }

                    runOnUiThread {
                        status.text = result
                        healthButton.isEnabled = true
                    }
                }
            }
        }

        layout.addView(title)
        layout.addView(message)
        layout.addView(healthButton)
        layout.addView(status)

        setContentView(layout)
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
