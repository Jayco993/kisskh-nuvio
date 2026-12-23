package app.tdl

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import engine.Engine
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var status: TextView
    private lateinit var input: EditText
    private lateinit var button: Button
    private lateinit var list: LinearLayout
    private var auth = ""
    private var shown = ""

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        status = TextView(this)
        input = EditText(this)
        button = Button(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
            fitsSystemWindows = true
            addView(status)
            addView(input)
            addView(button)
            addView(ScrollView(context).apply { addView(list) })
        }
        setContentView(root)
        button.setOnClickListener { submit() }
        askPermissions()
        startEngine(filesDir)
        startForegroundService(Intent(this, DownloadService::class.java))
        shared(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shared(intent)
    }

    private fun shared(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND) {
            input.setText(intent.getStringExtra(Intent.EXTRA_TEXT) ?: "")
        }
    }

    @SuppressLint("BatteryLife")
    private fun askPermissions() {
        val wanted = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) wanted.add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT <= 29) wanted.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (wanted.isNotEmpty()) requestPermissions(wanted.toTypedArray(), 1)
        if (!getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(packageName)) {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName"))
            )
        }
    }

    private fun submit() {
        val value = input.text.toString().trim()
        if (value.isEmpty()) return
        val step = auth
        button.isEnabled = false
        thread {
            var error: String? = null
            try {
                when (step) {
                    "need_phone" -> Engine.sendCode(value)
                    "need_code" -> Engine.signIn(value)
                    "need_password" -> Engine.password(value)
                    // Several links may be pasted at once.
                    else -> value.split(Regex("\\s+")).forEach { Engine.add(it) }
                }
            } catch (e: Exception) {
                error = e.message
            }
            runOnUiThread {
                button.isEnabled = true
                if (error == null) input.setText("") else Toast.makeText(this, error, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun refresh() {
        val json = Engine.status()
        if (json != shown) {
            shown = json
            val data = JSONObject(json)
            val step = data.getString("auth")
            if (step != auth) {
                auth = step
                showStep()
            }
            val error = data.getString("error")
            status.text = if (error.isEmpty()) title(step) else "${title(step)}\n$error"
            list.removeAllViews()
            val items = data.optJSONArray("items")
            for (i in 0 until (items?.length() ?: 0)) list.addView(row(items!!.getJSONObject(i)))
        }
        handler.postDelayed({ refresh() }, 1000)
    }

    private fun title(step: String) = when (step) {
        "need_phone" -> "Log in: phone number with country code"
        "need_code" -> "Enter the code Telegram sent you"
        "need_password" -> "Enter your two-step password"
        "ok" -> "Paste message links. Files go to Download/tdl"
        else -> "Connecting…"
    }

    private fun showStep() {
        // Keep a link shared into the app before the login state was known.
        if (auth != "ok") input.setText("")
        input.inputType = when (auth) {
            "need_phone" -> InputType.TYPE_CLASS_PHONE
            "need_code" -> InputType.TYPE_CLASS_NUMBER
            "need_password" -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        button.text = if (auth == "ok") "Download" else "Next"
    }

    private fun row(item: JSONObject): View {
        val size = item.getLong("size")
        val done = item.getLong("done")
        val percent = if (size > 0) done * 100 / size else 0
        val id = item.getLong("id")
        return TextView(this).apply {
            setPadding(0, 24, 0, 24)
            text = "${item.getString("name")}\n${item.getString("state")} $percent% " +
                "(${done / 1048576} / ${size / 1048576} MB)\n${item.getString("error")}"
            setOnLongClickListener {
                Engine.remove(id)
                true
            }
        }
    }

    override fun onResume() {
        super.onResume()
        shown = ""
        refresh()
    }

    override fun onPause() {
        handler.removeCallbacksAndMessages(null)
        super.onPause()
    }
}
