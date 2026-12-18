package com.example.contacts_phase1.intents

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.mockito.kotlin.any

/**
 * Mockito test: Context and PackageManager are mocks, so we can pretend the Flutter app
 * is installed or not without a phone.
 */
class FlutterAppLauncherTest {

    private lateinit var context: Context
    private lateinit var packageManager: PackageManager

    @Before
    fun setUp() {
        context = mock(Context::class.java)
        packageManager = mock(PackageManager::class.java)
        `when`(context.packageManager).thenReturn(packageManager)
    }

    @Test
    fun open_flutterAppInstalled_startsItInANewTask() {
        val launchIntent = mock(Intent::class.java)
        `when`(packageManager.getLaunchIntentForPackage(FlutterAppLauncher.FLUTTER_PACKAGE))
            .thenReturn(launchIntent)

        val opened = FlutterAppLauncher.open(context)

        assertTrue(opened)
        verify(launchIntent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        verify(context).startActivity(launchIntent)
    }

    @Test
    fun open_flutterAppMissing_returnsFalseAndStartsNothing() {
        `when`(packageManager.getLaunchIntentForPackage(FlutterAppLauncher.FLUTTER_PACKAGE))
            .thenReturn(null)

        val opened = FlutterAppLauncher.open(context)

        assertFalse(opened)
        verify(context, never()).startActivity(any())
    }

    @Test
    fun open_asksForTheFlutterPackageName() {
        FlutterAppLauncher.open(context)

        verify(packageManager).getLaunchIntentForPackage("com.example.flutter_contacts")
    }
}
