package com.simpleapp.nativeapp

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class MainActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var status: TextView
    private lateinit var chatView: TextView
    private lateinit var input: EditText
    private lateinit var sendButton: Button
    private lateinit var healthButton: Button
    private lateinit var startButton: Button
    private lateinit var stopButton: Button
    private lateinit var chatScroll: ScrollView

    private var checking = false
    private var sending = false

    private val retryRunnable = object : Runnable {
        override fun run() {
            checkBackendHealth()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 20, 20, 16)
            setBackgroundColor(Color.rgb(15, 23, 42))
        }

        val title = TextView(this).apply {
            text = "J.A.R.V.I.S. AI"
            textSize = 27f
            setTextColor(Color.rgb(34, 211, 238))
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 12)
        }

        status = TextView(this).apply {
            text = "Backend: Connecting..."
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 12)
        }

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        startButton = Button(this).apply {
            text = "Start"
            setOnClickListener {
                runTermuxCommand("start-backend.sh")
            }
        }

        stopButton = Button(this).apply {
            text = "Stop"
            setOnClickListener {
                runTermuxCommand("stop-backend.sh")
            }
        }

        healthButton = Button(this).apply {
            text = "Check"
            setOnClickListener {
                handler.removeCallbacks(retryRunnable)
                checkBackendHealth()
            }
        }

        controls.addView(startButton)
        controls.addView(stopButton)
        controls.addView(healthButton)

        val chatTitle = TextView(this).apply {
            text = "GEMINI CONVERSATION"
            textSize = 15f
            setTextColor(Color.rgb(34, 211, 238))
            setPadding(4, 18, 4, 12)
        }

        chatView = TextView(this).apply {
            text = "JARVIS: Hello! I am ready. Ask me anything."
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(14, 14, 14, 14)
            setTextIsSelectable(true)
        }

        chatScroll = ScrollView(this).apply {
            setBackgroundColor(Color.rgb(30, 41, 59))
            addView(chatView)
        }

        val chatParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        )

        input = EditText(this).apply {
            hint = "Ask JARVIS anything..."
            setHintTextColor(Color.LTGRAY)
            setTextColor(Color.WHITE)
            textSize = 16f
            setSingleLine(false)
            maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_SEND
            setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(30, 41, 59))
        }

        sendButton = Button(this).apply {
            text = "Send"
            setOnClickListener {
                sendMessage()
            }
        }

        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendMessage()
                true
            } else {
                false
            }
        }

        root.addView(title)
        root.addView(status)
        root.addView(controls)
        root.addView(chatTitle)
        root.addView(chatScroll, chatParams)
        root.addView(input)
        root.addView(sendButton)

        setContentView(root)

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
                grantResults[0] ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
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
            status.text = "Command not allowed"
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
            }, 2000)

        } catch (e: Exception) {
            startButton.isEnabled = true
            stopButton.isEnabled = true
            status.text = "Termux Error: ${e.message}"
        }
    }

    private fun checkBackendHealth() {
        if (checking || isFinishing || isDestroyed) return

        checking = true
        healthButton.isEnabled = false
        status.text = "Backend: Checking..."

        executor.execute {
            val result = requestBackend("/health")

            runOnUiThread {
                checking = false
                healthButton.isEnabled = true

                if (result == "{\"status\":\"ok\"}") {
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

    private fun sendMessage() {
        if (sending) return

        val message = input.text.toString().trim()

        if (message.isEmpty()) {
            input.error = "Enter a message"
            return
        }

        if (message.length > 8000) {
            input.error = "Message is too long"
            return
        }

        sending = true
        sendButton.isEnabled = false
        input.text.clear()

        appendChat("\nYOU: $message\n")
        appendChat("JARVIS: Thinking...\n")

        val thinkingText = "JARVIS: Thinking...\n"

        executor.execute {
            val answer = requestAi(message)

            runOnUiThread {
                val current = chatView.text.toString()
                chatView.text = current.removeSuffix(thinkingText)

                if (answer.startsWith("ERROR:")) {
                    appendChat("$answer\n")
                } else {
                    appendChat("JARVIS: $answer\n")
                }

                sending = false
                sendButton.isEnabled = true
                scrollChat()
            }
        }
    }

    private fun appendChat(text: String) {
        chatView.append(text)
        scrollChat()
    }

    private fun scrollChat() {
        chatScroll.post {
            chatScroll.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun requestAi(message: String): String {
        var connection: HttpURLConnection? = null

        return try {
            connection = URL(
                "http://127.0.0.1:3100/ai"
            ).openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = 10000
            connection.readTimeout = 40000
            connection.doOutput = true
            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=utf-8"
            )

            val body = JSONObject()
                .put("message", message)
                .toString()

            connection.outputStream.use {
                it.write(body.toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val response = stream?.bufferedReader()
                ?.use { it.readText() }
                ?: "{}"

            val json = JSONObject(response)

            if (code in 200..299) {
                json.optString("answer", "No answer received")
            } else {
                "ERROR: ${json.optString("error", "HTTP $code")}"
            }

        } catch (e: Exception) {
            "ERROR: ${e.message ?: "AI connection failed"}"
        } finally {
            connection?.disconnect()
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
