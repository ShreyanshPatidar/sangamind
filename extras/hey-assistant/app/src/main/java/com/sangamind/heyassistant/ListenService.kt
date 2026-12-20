package com.sangamind.heyassistant

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.util.Log
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

/** Foreground service: listens offline for the wake phrases, then opens the right assistant. */
class ListenService : Service(), RecognitionListener {
    private val main = Handler(Looper.getMainLooper())
    private var model: Model? = null
    private var speech: SpeechService? = null
    private var screenOn = true
    private var firing = false
    private var unlockReceiver: BroadcastReceiver? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            screenOn = i.action == Intent.ACTION_SCREEN_ON
            if (!screenOn && !Hub.screenOff(this@ListenService)) pause() else resume()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Hub.listener = this
        startForeground(1, notification("Starting…"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
        })
        StorageService.unpack(this, "model-en-us", "model",
            { m -> model = m; resume() },
            { e -> Log.e(TAG, "model unpack failed", e); notify("Speech model failed to load") })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        stopUnlockWait()
        speech?.let { it.stop(); it.shutdown() }
        speech = null
        model?.close(); model = null
        Hub.listener = null
        super.onDestroy()
    }

    /** Start listening, unless we should stay quiet right now. */
    fun resume() {
        main.post {
            val m = model ?: return@post
            if (speech != null) return@post
            if (!screenOn && !Hub.screenOff(this)) return@post
            try {
                val rec = Recognizer(m, 16000f, Phrases.grammar(Hub.name(this))).apply { setWords(true) }
                firing = false
                speech = SpeechService(rec, 16000f).also { it.startListening(this) }
                notify("Listening · Hey ${Hub.name(this).replaceFirstChar { it.uppercase() }} opens ${Hub.default(this).label}")
            } catch (e: Exception) {
                Log.e(TAG, "start listening failed", e); notify("Microphone busy, retrying")
                main.postDelayed({ resume() }, 5_000)
            }
        }
    }

    /** Stop listening and free the microphone so the assistant can use it. */
    fun pause() {
        main.post {
            speech?.let { it.stop(); it.shutdown() }
            speech = null
            notify("Paused")
        }
    }

    /** Wake the screen and open [a], asking for unlock first if the phone is locked. */
    fun open(a: Assistant) {
        val pm = getSystemService(PowerManager::class.java)
        @Suppress("DEPRECATION")
        pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "heyassistant:wake")
            .acquire(5_000)
        if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            // Neither app can show over the lock screen: show the unlock prompt and
            // open the app once the phone reports it is really unlocked.
            openAfterUnlock(a)
            startActivity(Intent(this, UnlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else if (!Hub.open(this, a)) {
            notify("${a.label} app is not installed")
            resume()
        }
    }

    private fun openAfterUnlock(a: Assistant) {
        stopUnlockWait()
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { stopUnlockWait(); Hub.open(this@ListenService, a) }
        }
        unlockReceiver = r
        registerReceiver(r, IntentFilter(Intent.ACTION_USER_PRESENT))
        main.postDelayed({ if (unlockReceiver === r) { stopUnlockWait(); resume() } }, 30_000)
    }

    private fun stopUnlockWait() {
        unlockReceiver?.let { runCatching { unregisterReceiver(it) } }
        unlockReceiver = null
    }

    // Decide only on a finished utterance; partial results fire on half-heard speech.
    override fun onPartialResult(hypothesis: String) {}
    override fun onResult(hypothesis: String) {
        val phrase = Phrases.heard(hypothesis, Hub.name(this)) ?: return
        if (firing) return
        firing = true
        val target = Phrases.route(phrase, Hub.default(this))
        Log.i(TAG, "heard \"$phrase\" -> ${target.label}")
        pause()
        main.post { open(target) }
    }
    override fun onFinalResult(hypothesis: String) {}
    override fun onError(e: Exception) { Log.e(TAG, "recognizer error", e); pause(); main.postDelayed({ resume() }, 3_000) }
    override fun onTimeout() { pause(); resume() }

    private fun notify(text: String) =
        getSystemService(NotificationManager::class.java).notify(1, notification(text))

    private fun notification(text: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("listen", "Wake word", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, "listen")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Hey Assistant")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object { const val TAG = "HeyAssistant" }
}
