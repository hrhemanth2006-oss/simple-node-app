package com.simpleapp.nativeapp

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.Intent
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
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var status: TextView
    private lateinit var responseView: TextView
    private lateinit var healthButton: Button
    private lateinit var fetchButton: Button
    private lateinit var startButton: Button
    private lateinit var stopButton: Button

    private var checking = false

    private val retryRunnable = object : Runnable {
        override fun run() {
            checkBackendHealth()
        }
    }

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

        status = TextView(this).apply {
            text = "Backend: Connecting..."
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }

        responseView = TextView(this).apply {
            text = "Backend Response: Not loaded"
            textSize = 16f
            setTextColor(Color.rgb(34, 211, 238))
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 16)
        }

        startButton = Button(this).apply {
            text = "Start Backend"
            setOnClickListener {
                runTermuxCommand("start-backend.sh")
            }
        }

        stopButton = Button(this).apply {
            text = "Stop Backend"
            setOnClickListener {
                runTermuxCommand("stop-backend.sh")
            }
        }

        healthButton = Button(this).apply {
            text = "Check Backend Health"
            setOnClickListener {
                handler.removeCallbacks(retryRunnable)
                checkBackendHealth()
            }
        }

        fetchButton = Button(this).apply {
            text = "Fetch Backend Message"
            setOnClickListener {
                fetchBackendMessage()
            }
        }

        layout.addView(title)
        layout.addView(message)
        layout.addView(startButton)
        layout.addView(stopButton)
        layout.addView(healthButton)
        layout.addView(status)
        layout.addView(fetchButton)
        layout.addView(responseView)

        setContentView(layout)

        if (checkSelfPermission("com.termux.permission.RUN_COMMAND") ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            runTermuxCommand("start-backend.sh")
        } else {
            requestPermissions(
                arrayOf("com.termux.permission.RUN_COMMAND"),
                1001
            )
        }

        checkBackendHealth()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == 1001) {
            if (grantResults.isNotEmpty() &&
                grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                runTermuxCommand("start-backend.sh")
            } else {
                status.text = "Termux permission denied"
            }
        }
    }

    private fun runTermuxCommand(scriptName: String) {
        val allowedScripts = setOf(
            "start-backend.sh",
            "stop-backend.sh"
        )

        if (scriptName !in allowedScripts) {
            status.text = "Backend: Command not allowed"
            return
        }

        startButton.isEnabled = false
        stopButton.isEnabled = false

        status.text = if (scriptName == "start-backend.sh") {
            "Backend: Starting..."
        } else {
            "Backend: Stopping..."
        }

        try {
            val scriptPath =
                "/data/data/com.termux/files/home/simple-node-app/$scriptName"

            val intent = Intent().apply {
                setClassName(
                    "com.termux",
                    "com.termux.app.RunCommandService"
                )

                action = "com.termux.RUN_COMMAND"

                putExtra(
                    "com.termux.RUN_COMMAND_PATH",
                    "/data/data/com.termux/files/usr/bin/bash"
                )

                putExtra(
                    "com.termux.RUN_COMMAND_ARGUMENTS",
                    arrayOf(scriptPath)
                )

                putExtra(
                    "com.termux.RUN_COMMAND_WORKDIR",
                    "/data/data/com.termux/files/home/simple-node-app"
                )

                putExtra(
                    "com.termux.RUN_COMMAND_BACKGROUND",
                    true
                )
            }

            startService(intent)

            handler.postDelayed({
                startButton.isEnabled = true
                stopButton.isEnabled = true
                checkBackendHealth()
            }, 1500)

        } catch (e: Exception) {
            startButton.isEnabled = true
            stopButton.isEnabled = true
            status.text =
                "Termux Error: ${e.message ?: "Command failed"}"
        }
    }

    private fun checkBackendHealth() {
        if (checking || isFinishing || isDestroyed) return

        checking = true
        healthButton.isEnabled = false
        status.text = "Backend: Checking..."

        executor.execute {
            val result = requestBackend("/health")
            val connected = result == "{\"status\":\"ok\"}"

            runOnUiThread {
                checking = false
                healthButton.isEnabled = true

                if (connected) {
                    status.text = "Backend: CONNECTED"
                    handler.removeCallbacks(retryRunnable)
                } else {
                    status.text = "Backend: $result"
                    handler.removeCallbacks(retryRunnable)
                    handler.postDelayed(retryRunnable, 5000)
                }
            }
        }
    }

    private fun fetchBackendMessage() {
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
        handler.removeCallbacks(retryRunnable)
        executor.shutdownNow()
        super.onDestroy()
    }
}
