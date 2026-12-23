package com.sangamind.heyassistant

import android.app.Activity
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * In-app updates from the "hey-assistant" GitHub release: reads version.json there, and if it is
 * newer than this app, downloads HeyAssistant.apk and opens Android's installer for it.
 */
object Updater {
    private const val BASE = "https://github.com/ShreyanshPatidar/sangamind/releases/download/hey-assistant/"
    private const val VERSION_URL = BASE + "version.json"
    private const val APK_URL = BASE + "HeyAssistant.apk"

    data class Latest(val code: Long, val name: String)

    fun installedCode(ctx: Context): Long = ctx.packageManager.getPackageInfo(ctx.packageName, 0).longVersionCode
    fun installedName(ctx: Context): String = ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"

    /** Looks up the latest release off the main thread; calls back on it with null if offline. */
    fun check(onResult: (Latest?) -> Unit) {
        val main = Handler(Looper.getMainLooper())
        Thread {
            val latest = runCatching {
                val c = URL(VERSION_URL).openConnection() as HttpURLConnection
                c.connectTimeout = 8_000; c.readTimeout = 8_000; c.instanceFollowRedirects = true
                c.useCaches = false
                val body = c.inputStream.bufferedReader().use { it.readText() }
                parse(body)
            }.getOrNull()
            main.post { onResult(latest) }
        }.start()
    }

    /** Reads {"versionCode": 12, "versionName": "0.1.12"}. */
    fun parse(json: String): Latest? {
        val code = Regex("\"versionCode\"\\s*:\\s*(\\d+)").find(json)?.groupValues?.get(1)?.toLongOrNull() ?: return null
        val name = Regex("\"versionName\"\\s*:\\s*\"([^\"]*)\"").find(json)?.groupValues?.get(1) ?: code.toString()
        return Latest(code, name)
    }

    /**
     * Downloads the new APK and opens the installer. Asks first for "Install unknown apps"
     * permission if this app doesn't have it yet; returns false in that case.
     */
    fun downloadAndInstall(activity: Activity, onProgress: (String) -> Unit): Boolean {
        if (!activity.packageManager.canRequestPackageInstalls()) {
            activity.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${activity.packageName}")))
            onProgress("Allow \"Install unknown apps\", then tap Update again")
            return false
        }
        val dm = activity.getSystemService(DownloadManager::class.java)
        val target = File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "HeyAssistant.apk")
        target.delete()
        val id = dm.enqueue(DownloadManager.Request(Uri.parse(APK_URL))
            .setTitle("Hey Assistant update")
            .setMimeType("application/vnd.android.package-archive")
            .setDestinationUri(Uri.fromFile(target))
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE))
        onProgress("Downloading…")

        val app = activity.applicationContext
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return
                app.unregisterReceiver(this)
                val uri = dm.getUriForDownloadedFile(id)
                if (uri == null) { onProgress("Download failed. Check your connection and try again."); return }
                onProgress("Opening installer…")
                app.startActivity(Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        app.registerReceiver(receiver, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), Context.RECEIVER_EXPORTED)
        return true
    }
}
