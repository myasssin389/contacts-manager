package com.example.contacts_phase1.intents

import android.content.Context
import android.content.Intent

/**
 * Phase 2 (Flutter as an outside project): opens the separate Flutter app in `flutter_contacts/`.
 * The two apps are different APKs, so we ask the PackageManager for the Flutter app's launcher
 * Intent by its package name (applicationId). On Android 11+ that only works because
 * AndroidManifest.xml lists the package in <queries> (package visibility).
 */
object FlutterAppLauncher {

    /** applicationId of the Flutter app (flutter_contacts/android/app/build.gradle.kts). */
    const val FLUTTER_PACKAGE = "com.example.flutter_contacts"

    /**
     * Starts the Flutter app. Returns false, and starts nothing, when it is not installed,
     * so the caller can tell the user how to install it.
     */
    fun open(context: Context): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(FLUTTER_PACKAGE) ?: return false
        // The Flutter app runs in its own task, so Back from it returns here.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }
}
