package app.tdl

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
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
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import engine.Engine
import org.json.JSONObject
import kotlin.concurrent.thread

private val BG = Color.parseColor("#0D0F12")
private val SURFACE = Color.parseColor("#171A1F")
private val RAISED = Color.parseColor("#22272E")
private val LINE = Color.parseColor("#2E353E")
private val ACCENT = Color.parseColor("#7CCBF5")
private val ON_ACCENT = Color.parseColor("#06202E")
private val CHIP_ON = Color.parseColor("#2C4450")
private val TEXT = Color.parseColor("#F1F4F7")
private val MUTED = Color.parseColor("#939EAA")
private val GOOD = Color.parseColor("#3DD68C")
private val BAD = Color.parseColor("#FF7378")
private val HUES = listOf("#1A72E8", "#D33490", "#9550EC", "#1E847A", "#BD5A1B", "#6566EC").map { Color.parseColor(it) }
private val FILTERS = listOf("All", "Downloading", "Done", "Failed")
private const val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
private const val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

private class Card(
    val view: LinearLayout,
    val tile: TextView,
    val name: TextView,
    val bar: ProgressBar,
    val info: TextView,
    val error: TextView
) {
    var group = ""
}

class MainActivity : Activity() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var login: View
    private lateinit var home: View
    private lateinit var loginTitle: TextView
    private lateinit var loginError: TextView
    private lateinit var loginInput: EditText
    private lateinit var loginButton: TextView
    private lateinit var spinner: ProgressBar
    private lateinit var homeError: TextView
    private lateinit var summary: TextView
    private lateinit var empty: TextView
    private lateinit var list: LinearLayout
    private val chips = ArrayList<TextView>()
    private val cards = LinkedHashMap<Long, Card>()
    private var filter = "All"
    private lateinit var savedPage: View
    private lateinit var downloadsPage: View
    private lateinit var savedList: LinearLayout
    private lateinit var savedNote: TextView
    private lateinit var more: TextView
    private lateinit var downloadsTab: TextView
    private lateinit var backTab: TextView
    private lateinit var addTab: TextView
    private var nextPage = 0
    private var loaded = false
    private var auth = ""
    private var shown = ""
    private var draft = ""
    private var openDraft = false
    private var sheet: Dialog? = null
    private var sheetInput: EditText? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.statusBarColor = BG
        window.navigationBarColor = BG
        login = loginScreen()
        home = homeScreen()
        val root = FrameLayout(this).apply {
            setBackgroundColor(BG)
            fitsSystemWindows = true
            addView(login, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(home, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        setContentView(root)
        showStep()
        askPermissions()
        startEngine(filesDir)
        startForegroundService(Intent(this, DownloadService::class.java))
        shared(intent)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun label(value: String, sp: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = value
        textSize = sp
        setTextColor(color)
        if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
    }

    private fun pill(value: String, fill: Int, color: Int, onTap: () -> Unit) = label(value, 15f, color, true).apply {
        gravity = Gravity.CENTER
        setPadding(dp(20), dp(12), dp(20), dp(12))
        background = RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), rounded(fill, 40), null)
        isClickable = true
        isFocusable = true
        setOnClickListener { onTap() }
    }

    private fun field(placeholder: String) = EditText(this).apply {
        hint = placeholder
        setHintTextColor(MUTED)
        setTextColor(TEXT)
        textSize = 16f
        background = rounded(RAISED, 16, LINE)
        setPadding(dp(16), dp(14), dp(16), dp(14))
    }

    private fun below(top: Int, width: Int = MATCH, height: Int = WRAP) =
        LinearLayout.LayoutParams(width, height).apply { topMargin = dp(top) }

    private fun loginScreen(): View {
        val logo = label("↓", 44f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#7CCBF5"), Color.parseColor("#9550EC"))
            ).apply { cornerRadius = dp(28).toFloat() }
        }
        loginTitle = label("", 16f, MUTED).apply { gravity = Gravity.CENTER }
        loginError = label("", 14f, BAD).apply { gravity = Gravity.CENTER }
        loginInput = field("")
        loginButton = pill("Continue", ACCENT, ON_ACCENT) { submitLogin() }
        spinner = ProgressBar(this).apply { indeterminateTintList = ColorStateList.valueOf(ACCENT) }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(72), dp(28), dp(28))
            addView(logo, LinearLayout.LayoutParams(dp(96), dp(96)))
            addView(label("tdl", 36f, TEXT, true), below(18, WRAP))
            addView(loginTitle, below(8))
            addView(spinner, below(24, WRAP))
            addView(loginInput, below(32))
            addView(loginButton, below(16, MATCH, dp(54)))
            addView(loginError, below(16))
        }
        return ScrollView(this).apply { addView(box) }
    }

    private fun homeScreen(): View {
        summary = label("", 14f, MUTED)
        homeError = label("", 14f, BAD)
        empty = label("", 16f, MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(72), 0, 0)
        }
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val row = LinearLayout(this)
        for (value in FILTERS) {
            val chip = pill(value, BG, TEXT) {
                filter = value
                applyFilter()
            }
            chips.add(chip)
            row.addView(chip, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(8) })
        }
        val scroller = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(row)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(110))
            addView(label("Downloads", 32f, TEXT, true))
            addView(summary, below(2))
            addView(scroller, below(18))
            addView(homeError, below(10))
            addView(list, below(0))
            addView(empty, below(0))
        }
        savedList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        savedNote = label("", 14f, MUTED)
        more = pill("Load older files", RAISED, TEXT) { loadSaved() }
        val savedBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(110))
            addView(label("Saved Messages", 30f, TEXT, true))
            addView(savedNote, below(2))
            addView(pill("↻  Refresh", SURFACE, ACCENT) { reload() }, below(14, WRAP))
            addView(savedList, below(4))
            addView(more, below(16))
        }
        savedPage = ScrollView(this).apply { addView(savedBox) }
        downloadsPage = ScrollView(this).apply { addView(box) }
        downloadsTab = pill("↓  Downloads", ACCENT, ON_ACCENT) { page(true) }
        backTab = pill("← Saved", SURFACE, TEXT) { page(false) }
        addTab = pill("+  Add link", ACCENT, ON_ACCENT) { openSheet("") }
        val dock = LinearLayout(this).apply {
            background = rounded(SURFACE, 40, LINE)
            elevation = dp(8).toFloat()
            setPadding(dp(6), dp(6), dp(6), dp(6))
            addView(backTab)
            addView(addTab)
            addView(downloadsTab)
        }
        page(false)
        return FrameLayout(this).apply {
            addView(savedPage, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(downloadsPage, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(dock, FrameLayout.LayoutParams(WRAP, WRAP, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = dp(20)
            })
        }
    }

    private fun page(downloads: Boolean) {
        savedPage.visibility = if (downloads) View.GONE else View.VISIBLE
        downloadsPage.visibility = if (downloads) View.VISIBLE else View.GONE
        downloadsTab.visibility = savedPage.visibility
        backTab.visibility = downloadsPage.visibility
        addTab.visibility = downloadsPage.visibility
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (auth == "ok" && downloadsPage.visibility == View.VISIBLE) page(false) else super.onBackPressed()
    }

    private fun reload() {
        if (!more.isEnabled) return
        nextPage = 0
        savedList.removeAllViews()
        loadSaved()
    }

    private fun loadSaved() {
        savedNote.text = "Loading…"
        more.visibility = View.VISIBLE
        var json = ""
        val offset = nextPage
        run(more, { json = Engine.saved(offset.toLong()) }) {
            val data = JSONObject(json)
            val files = data.getJSONArray("items")
            for (i in 0 until files.length()) savedList.addView(savedRow(files.getJSONObject(i)), below(10))
            nextPage = data.getInt("next")
            more.visibility = if (nextPage == 0) View.GONE else View.VISIBLE
            savedNote.text = "${savedList.childCount} files · tap to download"
        }
    }

    private fun savedRow(file: JSONObject): View {
        val id = file.getInt("id")
        val name = file.getString("name")
        val tile = label("↓", 22f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(HUES[id % HUES.size], 14)
        }
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(label(name, 15f, TEXT, true).apply {
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            })
            addView(label("${file.getLong("size") / 1048576} MB", 13f, MUTED), below(2))
        }
        return LinearLayout(this).apply {
            setGravity(Gravity.CENTER_VERTICAL)
            background = RippleDrawable(ColorStateList.valueOf(0x40FFFFFF), rounded(SURFACE, 22), null)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(tile, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(titles, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(14) })
            setOnClickListener {
                try {
                    Engine.add("saved:$id")
                    Toast.makeText(this@MainActivity, "Added to Downloads", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this@MainActivity, e.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun openSheet(extra: String) {
        if (sheet?.isShowing == true) return
        val input = field("Telegram message links").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 3
            maxLines = 6
            gravity = Gravity.TOP
            setText(listOf(draft, extra).filter { it.isNotEmpty() }.joinToString("\n"))
            setSelection(text.length)
        }
        val dialog = Dialog(this)
        lateinit var go: TextView
        go = pill("Download", ACCENT, ON_ACCENT) {
            val value = input.text.toString().trim()
            if (value.isNotEmpty()) run(go, { value.split(Regex("\\s+")).forEach { Engine.add(it) } }) {
                input.setText("")
                dialog.dismiss()
            }
        }
        val buttons = LinearLayout(this).apply {
            addView(pill("Paste", RAISED, TEXT) {
                val old = input.text.toString().trim()
                input.setText(listOf(old, clipboard()).filter { it.isNotEmpty() }.joinToString("\n"))
                input.setSelection(input.text.length)
            }, LinearLayout.LayoutParams(0, dp(52), 1f))
            addView(go, LinearLayout.LayoutParams(0, dp(52), 2f).apply { leftMargin = dp(10) })
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(SURFACE, 28)
            setPadding(dp(20), dp(20), dp(20), dp(20))
            addView(label("Add downloads", 22f, TEXT, true))
            addView(label("Saved to Download/tdl", 13f, MUTED), below(2))
            addView(input, below(16))
            addView(buttons, below(14))
        }
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(box)
        dialog.setOnDismissListener { draft = input.text.toString().trim() }
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        draft = ""
        sheet = dialog
        sheetInput = input
        dialog.show()
        dialog.window?.setLayout(MATCH, WRAP)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        shared(intent)
    }

    private fun shared(intent: Intent) {
        if (intent.action != Intent.ACTION_SEND) return
        val value = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        if (sheet?.isShowing == true) {
            sheetInput?.setText(value)
        } else {
            draft = value
            openDraft = true
            if (auth == "ok") showStep()
        }
    }

    private fun clipboard(): String {
        val clip = getSystemService(ClipboardManager::class.java).primaryClip
        if (clip == null || clip.itemCount == 0) return ""
        return clip.getItemAt(0).coerceToText(this).toString().trim()
    }

    @SuppressLint("BatteryLife")
    private fun askPermissions() {
        val wanted = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) wanted.add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT <= 29) wanted.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        if (wanted.isNotEmpty()) requestPermissions(wanted.toTypedArray(), 1)
        // Needed to resume partial files left by an earlier install.
        if (Build.VERSION.SDK_INT >= 30 && !android.os.Environment.isExternalStorageManager()) {
            startActivity(
                Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
            )
            return
        }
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
        run(loginButton, {
            when (step) {
                "need_phone" -> Engine.sendCode(value)
                "need_code" -> Engine.signIn(value)
                "need_password" -> Engine.password(value)
            }
        }) { loginInput.setText("") }
    }

    private fun run(button: TextView, work: () -> Unit, done: () -> Unit) {
        button.isEnabled = false
        button.alpha = 0.5f
        thread {
            var error: String? = null
            try {
                work()
            } catch (e: Exception) {
                error = e.message ?: "Something went wrong"
            }
            runOnUiThread {
                button.isEnabled = true
                button.alpha = 1f
                if (error == null) done() else Toast.makeText(this, error, Toast.LENGTH_LONG).show()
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
                val card = cards.getOrPut(id) { newCard(id).also { list.addView(it.view, below(12)) } }
                update(card, item)
            }
            for (id in cards.keys.filter { it !in seen }) cards.remove(id)?.let { list.removeView(it.view) }
            applyFilter()
        }
        handler.postDelayed({ refresh() }, 1000)
    }

    private fun applyFilter() {
        var visible = 0
        for (card in cards.values) {
            val show = filter == "All" || card.group == filter
            card.view.visibility = if (show) View.VISIBLE else View.GONE
            if (show) visible++
        }
        FILTERS.forEachIndexed { i, value ->
            val count = if (value == "All") cards.size else cards.values.count { it.group == value }
            val on = value == filter
            chips[i].text = "$value  $count"
            chips[i].setTextColor(if (on) ACCENT else TEXT)
            chips[i].background = rounded(if (on) CHIP_ON else BG, 40, if (on) null else LINE)
        }
        val busy = cards.values.count { it.group == "Downloading" }
        summary.text = if (busy > 0) "$busy in the queue" else "All quiet"
        empty.text = if (cards.isEmpty()) "Nothing here yet.\nFeed me a link ✨" else "No ${filter.lowercase()} files."
        empty.visibility = if (visible == 0) View.VISIBLE else View.GONE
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
        if (auth == "ok" && !loaded) {
            loaded = true
            // Posted so the first refresh finishes before the request starts.
            handler.post { reload() }
        }
        if (auth == "ok" && openDraft) {
            openDraft = false
            page(true)
            openSheet("")
        }
    }

    private fun newCard(id: Long): Card {
        val tile = label("↓", 22f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(HUES[Math.floorMod(id, HUES.size.toLong()).toInt()], 14)
        }
        val name = label("", 16f, TEXT, true).apply {
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        val info = label("", 13f, MUTED)
        val titles = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(name)
            addView(info, below(2))
        }
        val remove = label("✕", 16f, MUTED).apply {
            gravity = Gravity.CENTER
            contentDescription = "Remove download"
            setOnClickListener { confirmRemove(id) }
        }
        val top = LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(tile, LinearLayout.LayoutParams(dp(48), dp(48)))
            addView(titles, LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(14) })
            addView(remove, LinearLayout.LayoutParams(dp(44), dp(44)))
        }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressDrawable = LayerDrawable(
                arrayOf(rounded(RAISED, 4), ClipDrawable(rounded(Color.WHITE, 4), Gravity.LEFT, ClipDrawable.HORIZONTAL))
            ).apply {
                setId(0, android.R.id.background)
                setId(1, android.R.id.progress)
            }
        }
        val error = label("", 13f, BAD)
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(SURFACE, 22)
            setPadding(dp(14), dp(14), dp(14), dp(16))
            addView(top)
            addView(bar, below(12, MATCH, dp(8)))
            addView(error, below(6))
        }
        return Card(view, tile, name, bar, info, error)
    }

    private fun update(card: Card, item: JSONObject) {
        val size = item.getLong("size")
        val done = item.getLong("done")
        val percent = if (size > 0) done * 100 / size else 0
        val state = item.getString("state")
        val error = item.getString("error")
        card.group = when {
            state == "active" || state == "queued" -> "Downloading"
            error.isNotEmpty() -> "Failed"
            percent >= 100 || state == "done" -> "Done"
            else -> ""
        }
        val color = when (card.group) {
            "Downloading" -> ACCENT
            "Failed" -> BAD
            "Done" -> GOOD
            else -> MUTED
        }
        card.name.text = item.getString("name").ifEmpty { "Waiting for file name" }
        card.tile.text = when (card.group) {
            "Done" -> "✓"
            "Failed" -> "!"
            else -> "↓"
        }
        card.bar.progress = percent.toInt()
        card.bar.progressTintList = ColorStateList.valueOf(color)
        val megabytes = if (size > 0) "  ·  ${done / 1048576} of ${size / 1048576} MB" else ""
        card.info.text = "${state.replaceFirstChar { it.uppercase() }}  ·  $percent%$megabytes"
        card.info.setTextColor(color)
        val failed = card.group == "Failed"
        val link = item.getString("link")
        card.error.text = if (failed) "$error\nTap to retry" else error
        card.error.visibility = if (error.isEmpty()) View.GONE else View.VISIBLE
        card.view.setOnClickListener(if (failed) View.OnClickListener { Engine.add(link) } else null)
        card.view.isClickable = failed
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
