package com.letobank.companion

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {

    /**
     * Text handed over by the system share sheet. Kept as Compose state so a
     * share that arrives while the app is already open still reaches the form.
     */
    private var pendingShare by mutableStateOf<String?>(null)

    /** Which screen is showing. Back goes from Settings to capture. */
    private var showingSettings by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Syncer.schedulePeriodic(this)
        pendingShare = sharedText(intent)
        showingSettings = !Prefs(this).configured

        setContent {
            LetoBankTheme {
                BackHandler(enabled = showingSettings) {
                    showingSettings = false
                }
                if (showingSettings) {
                    SettingsScreen(onBack = { showingSettings = false })
                } else {
                    CaptureScreen(
                        sharedText = pendingShare,
                        onSharedConsumed = { pendingShare = null },
                        onOpenSettings = { showingSettings = true },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val share = sharedText(intent)
        pendingShare = share
        // A share should show the form, even if Settings was open.
        if (share != null) showingSettings = false
    }

    private fun sharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val body = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()
        return body?.takeIf { it.isNotEmpty() }
            ?: subject?.takeIf { it.isNotEmpty() }
    }
}
