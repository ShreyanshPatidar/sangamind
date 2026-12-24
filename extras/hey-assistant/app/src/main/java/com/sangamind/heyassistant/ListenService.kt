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
import android.media.AudioManager
import android.media.AudioRecordingConfiguration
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

    // Android silences our mic while another app (a call, a voice chat) is recording.
    private val recCallback = object : AudioManager.AudioRecordingCallback() {
        override fun onRecordingConfigChanged(configs: MutableList<AudioRecordingConfiguration>) {
            if (speech == null) return
            if (configs.any { it.isClientSilenced }) {
                Hub.report(state = "Silenced: another app is using the mic")
                notify("Silenced while another app uses the mic")
            } else {
                Hub.report(state = "Listening")
                notify(listeningText())
            }
        }
    }

    private fun listeningText() =
        "Listening · Hey ${Hub.name(this).replaceFirstChar { it.uppercase() }} opens ${Hub.default(this).label}"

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
        Hub.report(state = "Loading the speech model…")
        try {
            startForeground(1, notification("Starting…"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (e: Exception) {
            Log.e(TAG, "could not start in the foreground", e)
            Hub.report(state = "Couldn't start: open Sangavox and tap the button")
            stopSelf(); return
        }
        getSystemService(AudioManager::class.java).registerAudioRecordingCallback(recCallback, main)
        registerReceiver(screenReceiver, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_SCREEN_OFF)
        })
        StorageService.unpack(this, "model-en-us", "model",
            { m -> model = m; resume() },
            { e -> Log.e(TAG, "model unpack failed", e); notify("Speech model failed to load")
                Hub.report(state = "Speech model failed to load: ${e.message}") })
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        runCatching { getSystemService(AudioManager::class.java).unregisterAudioRecordingCallback(recCallback) }
        runCatching { unregisterReceiver(screenReceiver) }
        if (!Hub.state.startsWith("Couldn't")) Hub.report(state = "Off")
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
                notify(listeningText())
                Hub.report(state = "Listening")
            } catch (e: Exception) {
                Log.e(TAG, "start listening failed", e); notify("Microphone busy, retrying")
                Hub.report(state = "Microphone busy, retrying…")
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
            Hub.report(state = "Paused")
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

    /** Opens Sangavox straight into "say what to log", after unlock if the phone is locked. */
    private fun openLog() {
        val pm = getSystemService(PowerManager::class.java)
        @Suppress("DEPRECATION")
        pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "heyassistant:wake").acquire(5_000)
        val go = { startActivity(Intent(this, MainActivity::class.java)
            .putExtra(MainActivity.EXTRA_LOG, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        if (getSystemService(KeyguardManager::class.java).isKeyguardLocked) {
            stopUnlockWait()
            val r = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) { stopUnlockWait(); go() } }
            unlockReceiver = r
            registerReceiver(r, IntentFilter(Intent.ACTION_USER_PRESENT))
            main.postDelayed({ if (unlockReceiver === r) { stopUnlockWait(); resume() } }, 30_000)
            startActivity(Intent(this, UnlockActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else go()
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
    override fun onPartialResult(hypothesis: String) {
        // Shown live on the app screen so you can see it hearing you; never used to trigger.
        Regex("\"partial\"\\s*:\\s*\"([^\"]+)\"").find(hypothesis)?.groupValues?.get(1)
            ?.takeIf { it != "[unk]" }?.let { Hub.report(heard = it.replace("[unk]", "…").trim()) }
    }
    override fun onResult(hypothesis: String) {
        Regex("\"text\"\\s*:\\s*\"([^\"]+)\"").find(hypothesis)?.groupValues?.get(1)
            ?.takeIf { it != "[unk]" }?.let { Hub.report(heard = it.replace("[unk]", "…").trim()) }
        val phrase = Phrases.heard(hypothesis, Hub.name(this)) ?: return
        if (firing) return
        firing = true
        if (Phrases.isLog(phrase)) {
            Log.i(TAG, "heard \"$phrase\" -> log")
            runCatching {
                getSystemService(android.os.Vibrator::class.java)
                    .vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_HEAVY_CLICK))
            }
            pause()
            main.post { openLog() }
            return
        }
        val target = Phrases.route(phrase, Hub.default(this))
        Log.i(TAG, "heard \"$phrase\" -> ${target.label}")
        runCatching {
            getSystemService(android.os.Vibrator::class.java)
                .vibrate(android.os.VibrationEffect.createPredefined(android.os.VibrationEffect.EFFECT_HEAVY_CLICK))
        }
        pause()
        main.post { open(target) }
        // Normally listening restarts when you leave the assistant; this is a backstop.
        main.postDelayed({ if (speech == null && unlockReceiver == null) resume() }, 120_000)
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
            .setContentTitle("Sangavox")
            .setContentText(text)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
    }

    companion object { const val TAG = "HeyAssistant" }
}
