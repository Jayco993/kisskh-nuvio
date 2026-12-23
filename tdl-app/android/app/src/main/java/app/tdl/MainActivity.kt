package app.tdl

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import engine.Engine
import org.json.JSONObject
import kotlin.concurrent.thread

private val BG = Color.parseColor("#0F1620")
private val SURFACE = Color.parseColor("#1A2533")
private val FIELD = Color.parseColor("#111B27")
private val ACCENT = Color.parseColor("#2F8FE8")
private val TEXT = Color.parseColor("#EEF3F8")
private val MUTED = Color.parseColor("#8A9BAE")
private val GOOD = Color.parseColor("#48C78E")
private val BAD = Color.parseColor("#F26D6D")
private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

private class Card(
    val view: LinearLayout,
    val name: TextView,
    val bar: ProgressBar,
    val info: TextView,
    val error: TextView
)

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var login: View
    private lateinit var home: View
    private lateinit var loginTitle: TextView
    private lateinit var loginError: TextView
    private lateinit var loginInput: EditText
    private lateinit var loginButton: Button
    private lateinit var spinner: ProgressBar
    private lateinit var linkInput: EditText
    private lateinit var downloadButton: Button
    private lateinit var homeError: TextView
    private lateinit var empty: TextView
    private lateinit var list: LinearLayout
    private val cards = LinkedHashMap<Long, Card>()
    private var auth = ""
    private var shown = ""

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        login = loginScreen()
        home = homeScreen()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            fitsSystemWindows = true
            addView(login, LinearLayout.LayoutParams(MATCH, MATCH))
            addView(home, LinearLayout.LayoutParams(MATCH, MATCH))
        }
        setContentView(root)
        showStep()
        askPermissions()
        startEngine(filesDir)
        startForegroundService(Intent(this, DownloadService::class.java))
        shared(intent)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun label(value: String, sp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = sp
        setTextColor(color)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun field(placeholder: String) = EditText(this).apply {
        hint = placeholder
        setHintTextColor(MUTED)
        setTextColor(TEXT)
        textSize = 16f
        background = rounded(FIELD, 14)
        setPadding(dp(16), dp(14), dp(16), dp(14))
    }

    private fun action(value: String, color: Int, onTap: () -> Unit) = Button(this).apply {
        text = value
        isAllCaps = false
        textSize = 16f
        setTextColor(TEXT)
        typeface = Typeface.DEFAULT_BOLD
        stateListAnimator = null
        background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), rounded(color, 14), null)
        setOnClickListener { onTap() }
    }

    private fun below(top: Int, width: Int = MATCH, height: Int = WRAP) =
        LinearLayout.LayoutParams(width, height).apply { topMargin = dp(top) }

    private fun loginScreen(): View {
        val logo = label("↓", 40f, TEXT, true).apply {
            gravity = Gravity.CENTER
            background = rounded(ACCENT, 44)
        }
        loginTitle = label("", 16f, MUTED).apply { gravity = Gravity.CENTER }
        loginError = label("", 14f, BAD).apply { gravity = Gravity.CENTER }
        loginInput = field("")
        loginButton = action("Next", ACCENT) { submitLogin() }
        spinner = ProgressBar(this).apply { indeterminateTintList = ColorStateList.valueOf(ACCENT) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(56), dp(28), dp(28))
            addView(logo, LinearLayout.LayoutParams(dp(88), dp(88)))
            addView(label("tdl", 32f, TEXT, true), below(16, WRAP))
            addView(loginTitle, below(8))
            addView(spinner, below(24, WRAP))
            addView(loginInput, below(32))
            addView(loginButton, below(16, MATCH, dp(54)))
            addView(loginError, below(16))
        }
        return ScrollView(this).apply { addView(box) }
    }

    private fun homeScreen(): View {
        linkInput = field("Paste Telegram message links").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            maxLines = 5
            gravity = Gravity.TOP
        }
        downloadButton = action("Download", ACCENT) { addLinks() }
        val buttons = LinearLayout(this).apply {
            addView(action("Paste", FIELD) { paste() }, LinearLayout.LayoutParams(0, dp(52), 1f))
            addView(downloadButton, LinearLayout.LayoutParams(0, dp(52), 2f).apply { leftMargin = dp(10) })
        }
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(SURFACE, 20)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(linkInput, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(buttons, below(12))
        }
        homeError = label("", 14f, BAD)
        empty = label("No downloads yet.\nPaste a link above to start.", 15f, MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(48), 0, 0)
        }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(24))
            addView(label("tdl", 28f, TEXT, true))
            addView(label("Files are saved to Download/tdl", 14f, MUTED), below(2))
            addView(composer, below(18))
            addView(homeError, below(10))
            addView(label("Downloads", 18f, TEXT, true), below(12))
            addView(empty, below(0))
            addView(list, below(0))
        }
        return ScrollView(this).apply { addView(box) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shared(intent)
    }

    private fun shared(intent: Intent) {
        if (intent.action == Intent.ACTION_SEND) {
            linkInput.setText(intent.getStringExtra(Intent.EXTRA_TEXT) ?: "")
        }
    }

    private fun paste() {
        val clip = getSystemService(ClipboardManager::class.java).primaryClip
        if (clip == null || clip.itemCount == 0) return
        val pasted = clip.getItemAt(0).coerceToText(this).toString().trim()
        val old = linkInput.text.toString().trim()
        linkInput.setText(if (old.isEmpty()) pasted else "$old\n$pasted")
        linkInput.setSelection(linkInput.text.length)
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

    private fun submitLogin() {
        val value = loginInput.text.toString().trim()
        if (value.isEmpty()) return
        val step = auth
        run(loginButton, loginInput) {
            when (step) {
                "need_phone" -> Engine.sendCode(value)
                "need_code" -> Engine.signIn(value)
                "need_password" -> Engine.password(value)
            }
        }
    }

    private fun addLinks() {
        val value = linkInput.text.toString().trim()
        if (value.isEmpty()) return
        // Several links may be pasted at once.
        run(downloadButton, linkInput) { value.split(Regex("\\s+")).forEach { Engine.add(it) } }
    }

    private fun run(button: Button, input: EditText, work: () -> Unit) {
        button.isEnabled = false
        button.alpha = 0.5f
        thread {
            var error: String? = null
            try {
                work()
            } catch (e: Exception) {
                error = e.message
            }
            runOnUiThread {
                button.isEnabled = true
                button.alpha = 1f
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
                loginInput.setText("")
                showStep()
            }
            val error = data.getString("error")
            for (view in listOf(loginError, homeError)) {
                view.text = error
                view.visibility = if (error.isEmpty()) View.GONE else View.VISIBLE
            }
            val items = data.optJSONArray("items")
            val seen = HashSet<Long>()
            for (i in 0 until (items?.length() ?: 0)) {
                val item = items!!.getJSONObject(i)
                val id = item.getLong("id")
                seen.add(id)
                // Cards are updated in place so a tap is not lost while progress changes.
                val card = cards.getOrPut(id) { newCard(id).also { list.addView(it.view, below(10)) } }
                update(card, item)
            }
            for (id in cards.keys.filter { it !in seen }) cards.remove(id)?.let { list.removeView(it.view) }
            empty.visibility = if (cards.isEmpty()) View.VISIBLE else View.GONE
        }
        handler.postDelayed({ refresh() }, 1000)
    }

    private fun showStep() {
        val asking = auth == "need_phone" || auth == "need_code" || auth == "need_password"
        login.visibility = if (auth == "ok") View.GONE else View.VISIBLE
        home.visibility = if (auth == "ok") View.VISIBLE else View.GONE
        spinner.visibility = if (asking) View.GONE else View.VISIBLE
        loginInput.visibility = if (asking) View.VISIBLE else View.GONE
        loginButton.visibility = loginInput.visibility
        loginTitle.text = when (auth) {
            "need_phone" -> "Log in with your Telegram number"
            "need_code" -> "Enter the code Telegram sent you"
            "need_password" -> "Enter your two-step password"
            else -> "Connecting…"
        }
        loginInput.hint = when (auth) {
            "need_phone" -> "Phone number with country code"
            "need_code" -> "Code"
            else -> "Password"
        }
        loginInput.inputType = when (auth) {
            "need_phone" -> InputType.TYPE_CLASS_PHONE
            "need_code" -> InputType.TYPE_CLASS_NUMBER
            else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
    }

    private fun newCard(id: Long): Card {
        val name = label("", 16f, TEXT, true).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply { max = 100 }
        val info = label("", 13f, MUTED)
        val error = label("", 13f, BAD)
        val remove = label("Remove", 14f, MUTED, true).apply {
            setPadding(dp(16), dp(10), 0, dp(10))
            setOnClickListener { confirmRemove(id) }
        }
        val bottom = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(info, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(remove)
        }
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(SURFACE, 16)
            setPadding(dp(16), dp(14), dp(16), dp(6))
            addView(name)
            addView(bar, below(10))
            addView(error)
            addView(bottom)
        }
        return Card(view, name, bar, info, error)
    }

    private fun update(card: Card, item: JSONObject) {
        val size = item.getLong("size")
        val done = item.getLong("done")
        val percent = if (size > 0) done * 100 / size else 0
        val state = item.getString("state")
        val error = item.getString("error")
        val color = when {
            state == "active" || state == "queued" -> ACCENT
            error.isNotEmpty() -> BAD
            percent >= 100 -> GOOD
            else -> MUTED
        }
        card.name.text = item.getString("name").ifEmpty { "Waiting for file name" }
        card.bar.progress = percent.toInt()
        card.bar.progressTintList = ColorStateList.valueOf(color)
        val megabytes = if (size > 0) ", ${done / 1048576} of ${size / 1048576} MB" else ""
        card.info.text = "${state.replaceFirstChar { it.uppercase() }} $percent%$megabytes"
        card.error.text = error
        card.error.visibility = if (error.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun confirmRemove(id: Long) {
        AlertDialog.Builder(this)
            .setTitle("Remove this download?")
            .setPositiveButton("Remove") { _, _ -> Engine.remove(id) }
            .setNegativeButton("Keep", null)
            .show()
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
