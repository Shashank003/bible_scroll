package com.coderustlers.stillword

import androidx.compose.ui.text.font.FontFamily
import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal const val StillmodeAppsKey = "stillmode.apps"
internal const val StillmodeEnabledKey = "stillmode.enabled"
internal const val StillmodeConsentKey = "stillmode.consent"
internal const val StillmodeRoute = "open_stillmode"

@Suppress("DEPRECATION")
internal fun stillmodeApps(context: Context): List<Pair<String, String>> {
    val manager = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    val homePackages = manager.queryIntentActivities(home, 0).map { it.activityInfo.packageName }.toSet()
    val dialer = context.getSystemService(android.telecom.TelecomManager::class.java)?.defaultDialerPackage
    return manager.queryIntentActivities(launcher, 0)
        .map { it.activityInfo.applicationInfo }
        .filter {
            it.packageName != context.packageName && it.packageName !in homePackages && it.packageName != dialer &&
                (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0
        }
        .distinctBy { it.packageName }
        .map { it.packageName to it.loadLabel(manager).toString() }
        .sortedBy { it.second }
}

internal fun stillmodeConnected(context: Context): Boolean {
    val component = ComponentName(context, StillmodeAccessibilityService::class.java)
    val manager = context.getSystemService(AccessibilityManager::class.java)
    return manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { ComponentName.unflattenFromString(it.id) == component }
}

class StillmodeAccessibilityService : AccessibilityService() {
    override fun onInterrupt() = Unit

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val prefs = getSharedPreferences("bible_reader", MODE_PRIVATE)
        if (!prefs.getBoolean(StillmodeEnabledKey, false) ||
            !prefs.getBoolean(StillmodeConsentKey, false) ||
            prefs.getString("prayer.completed", null) == readingDate()) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val opened = event.packageName?.toString() ?: return
        if (opened == packageName || opened !in prefs.getStringSet(StillmodeAppsKey, emptySet()).orEmpty()) return

        startActivity(Intent(this, StillmodePauseActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
    }
}

class StillmodePauseActivity : ComponentActivity() {
    private fun leaveApp() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                BackHandler { leaveApp() }
                Column(
                    Modifier.fillMaxSize().background(ReaderCream).safeDrawingPadding().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                ) {
                    AppGlyph(AppIcon.Leaf, ReaderBrown, Modifier.size(40.dp))
                    Text("Paused by Stillmode", color = ReaderInk, fontFamily = FontFamily.Serif,
                        fontSize = 28.sp, textAlign = TextAlign.Center)
                    Text("Finish today’s prayer to reopen your selected apps.",
                        color = ReaderInk, textAlign = TextAlign.Center)
                    HomeButton("Open Stillword", onClick = {
                        startActivity(Intent(this@StillmodePauseActivity, MainActivity::class.java)
                            .putExtra(StillmodeRoute, true)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                        finish()
                    })
                    TextButton(onClick = { leaveApp() }) { Text("Go to Home screen", color = ReaderBrown) }
                    TextButton(onClick = {
                        getSharedPreferences("bible_reader", MODE_PRIVATE).edit()
                            .putBoolean(StillmodeEnabledKey, false).apply()
                        finish()
                    }) { Text("Turn off Stillmode", color = ReaderBrown) }
                }
            }
        }
    }
}
