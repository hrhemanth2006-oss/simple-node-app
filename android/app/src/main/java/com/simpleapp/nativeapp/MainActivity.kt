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
            setPadding(0, 24, 0, 24)
        }

        val status = TextView(this).apply {
            text = "Backend: Not checked"
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }

        val responseView = TextView(this).apply {
            text = "Backend Response: Not loaded"
            textSize = 16f
            setTextColor(Color.rgb(34, 211, 238))
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }

        val healthButton = Button(this).apply {
            text = "Check Backend Health"
        }

        val fetchButton = Button(this).apply {
            text = "Fetch Backend Message"
        }

        healthButton.setOnClickListener {
            healthButton.isEnabled = false
            status.text = "Backend: Checking..."

            executor.execute {
                val result = requestBackend("/health")

                runOnUiThread {
                    status.text = if (result == "{\"status\":\"ok\"}") {
                        "Backend: CONNECTED"
                    } else {
                        "Backend: $result"
                    }
                    healthButton.isEnabled = true
                }
            }
        }

        fetchButton.setOnClickListener {
            fetchButton.isEnabled = false
            responseView.text = "Backend Response: Loading..."

            executor.execute {
                val result = requestBackend("/")

                runOnUiThread {
                    responseView.text = "Backend Response: $result"
                    fetchButton.isEnabled = true
                }
            }
        }

        layout.addView(title)
        layout.addView(message)
        layout.addView(healthButton)
        layout.addView(status)
        layout.addView(fetchButton)
        layout.addView(responseView)

        setContentView(layout)
    }

    private fun requestBackend(path: String): String {
        var connection: HttpURLConnection? = null

        return try {
            connection = URL(
                "http://127.0.0.1:3100$path"
            ).openConnection() as HttpURLConnection

            connection.requestMethod = "GET"
            connection.connectTimeout = 5000
            connection.readTimeout = 5000

            val code = connection.responseCode

            if (code == 200) {
                connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }
                    .trim()
            } else {
                "HTTP Error $code"
            }
        } catch (e: Exception) {
            "DISCONNECTED: ${e.message ?: "Connection failed"}"
        } finally {
            connection?.disconnect()
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
