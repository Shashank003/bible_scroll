package com.coderustlers.stillword

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf

class MainActivity : ComponentActivity() {
    private val openStillmode = mutableStateOf(false)

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleWidget(intent)
    }
    private fun handleWidget(intent: android.content.Intent) {
        if (intent.getBooleanExtra(StillmodeRoute, false)) {
            openStillmode.value = true
            intent.removeExtra(StillmodeRoute)
        }
        intent.getStringExtra("widget_verse")?.takeIf {it.matches(Regex("[A-Z0-9]{3}\\.[0-9]+\\.[0-9]+"))}?.let {WidgetNavigation.verse=it}
        intent.removeExtra("widget_verse")
    }
    override fun onStart() {
        super.onStart()
        Subscriptions.refresh()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleWidget(intent)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = lightColorScheme(
                primary = Color(0xFF793C1B), background = Color(0xFFFFF7EC),
                surface = Color(0xFFFFFCF7), onBackground = Color(0xFF292421)
            )) {
                val subscription by Subscriptions.state.collectAsState()
                if (subscription.hasAccess) {
                    StillwordApp(openStillmode.value) { openStillmode.value = false }
                } else StillwordOnboarding()
            }
        }
    }
}
