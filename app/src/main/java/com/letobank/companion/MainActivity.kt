package com.letobank.companion

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    /**
     * Text handed over by the system share sheet. Kept as Compose state so a
     * share that arrives while the app is already open still reaches the form.
     */
    private var pendingShare by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Syncer.schedulePeriodic(this)
        pendingShare = sharedText(intent)

        val startOnSettings = !Prefs(this).configured

        setContent {
            LetoBankTheme {
                var onSettings by remember { mutableStateOf(startOnSettings) }
                if (onSettings) {
                    SettingsScreen(onBack = { onSettings = false })
                } else {
                    CaptureScreen(
                        sharedText = pendingShare,
                        onSharedConsumed = { pendingShare = null },
                        onOpenSettings = { onSettings = true },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingShare = sharedText(intent)
    }

    private fun sharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val body = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()
        return body?.takeIf { it.isNotEmpty() }
            ?: subject?.takeIf { it.isNotEmpty() }
    }
}
