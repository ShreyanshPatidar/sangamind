package com.sangamind.heyassistant

import android.app.Activity
import android.app.KeyguardManager
import android.os.Bundle

/** Invisible screen over the lock screen that brings up fingerprint, face or PIN, then closes. */
class UnlockActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        // ListenService opens the app on USER_PRESENT: some phones report success here too early.
        getSystemService(KeyguardManager::class.java).requestDismissKeyguard(this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { finish() }
                override fun onDismissCancelled() { finish() }
                override fun onDismissError() { finish() }
            })
    }
}
