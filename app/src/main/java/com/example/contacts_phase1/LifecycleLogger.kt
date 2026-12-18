package com.example.contacts_phase1

import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Lab 2 (activity lifecycle, logs display): writes each lifecycle callback of a screen to Logcat.
 * In Android Studio open Logcat and filter by the tag ContactsLifecycle, then rotate the phone,
 * press Home or open another screen to watch onCreate, onStart, onResume, onPause, onStop and onDestroy.
 *
 * Each Activity adds it in onCreate with: lifecycle.addObserver(LifecycleLogger("MainActivity"))
 */
class LifecycleLogger(private val screen: String) : DefaultLifecycleObserver {

    override fun onCreate(owner: LifecycleOwner) = log("onCreate")

    override fun onStart(owner: LifecycleOwner) = log("onStart")

    override fun onResume(owner: LifecycleOwner) = log("onResume")

    override fun onPause(owner: LifecycleOwner) = log("onPause")

    override fun onStop(owner: LifecycleOwner) = log("onStop")

    override fun onDestroy(owner: LifecycleOwner) = log("onDestroy")

    private fun log(callback: String) {
        Log.d(TAG, "$screen: $callback")
    }

    companion object {
        const val TAG = "ContactsLifecycle"
    }
}
