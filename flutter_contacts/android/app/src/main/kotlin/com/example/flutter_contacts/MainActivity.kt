package com.example.flutter_contacts

import android.content.Intent
import android.os.Bundle
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

/**
 * Receives text that another app shares with this one (the ACTION_SEND filter in AndroidManifest.xml)
 * and keeps it until the Dart side asks for it on the "flutter_contacts/share" channel.
 * Dart asks when the app starts and each time it comes back to the front, then opens a new contact.
 */
class MainActivity : FlutterActivity() {
    private var sharedText: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After the activity is recreated the Intent is the old one, already handled.
        if (savedInstanceState == null) sharedText = readSharedText(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readSharedText(intent)?.let { sharedText = it }
    }

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, CHANNEL).setMethodCallHandler { call, result ->
            if (call.method == "takeSharedText") {
                // Given once, so the form does not open again the next time the app comes back.
                result.success(sharedText)
                sharedText = null
            } else {
                result.notImplemented()
            }
        }
    }

    private fun readSharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        return intent.getStringExtra(Intent.EXTRA_TEXT)
    }

    private companion object {
        const val CHANNEL = "flutter_contacts/share"
    }
}
