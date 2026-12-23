package app.tdl

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import engine.Engine
import org.json.JSONObject
import java.io.File

/** Keeps the process, CPU and Wi-Fi alive while the Go engine works. */
class DownloadService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wake: PowerManager.WakeLock
    private lateinit var wifi: WifiManager.WifiLock

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("dl", "Downloads", NotificationManager.IMPORTANCE_LOW)
        )
        wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tdl:download")
        @Suppress("DEPRECATION")
        wifi = applicationContext.getSystemService(WifiManager::class.java)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "tdl:download")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, notification("Starting"), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(1, notification("Starting"))
        }
        startEngine(filesDir)
        handler.removeCallbacksAndMessages(null)
        tick()
        return START_STICKY
    }

    private fun tick() {
        val items = JSONObject(Engine.status()).optJSONArray("items")
        var text = "Idle"
        var busy = false
        for (i in 0 until (items?.length() ?: 0)) {
            val it = items!!.getJSONObject(i)
            val state = it.getString("state")
            if (state == "queued" || state == "active") busy = true
            if (state == "active") {
                val size = it.getLong("size")
                val percent = if (size > 0) it.getLong("done") * 100 / size else 0
                text = "$percent% ${it.getString("name")}"
            }
        }
        // Hold the locks only while there is work, to spare the battery.
        if (busy) {
            if (!wake.isHeld) wake.acquire()
            if (!wifi.isHeld) wifi.acquire()
        } else {
            release()
        }
        getSystemService(NotificationManager::class.java).notify(1, notification(text))
        handler.postDelayed({ tick() }, 2000)
    }

    private fun notification(text: String): Notification =
        Notification.Builder(this, "dl")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("tdl")
            .setContentText(text)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(
                PendingIntent.getActivity(
                    this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
                )
            )
            .build()

    private fun release() {
        if (wake.isHeld) wake.release()
        if (wifi.isHeld) wifi.release()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        release()
        super.onDestroy()
    }
}

fun startEngine(stateDir: File) {
    val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    Engine.start(stateDir.absolutePath, File(downloads, "tdl").absolutePath)
}
