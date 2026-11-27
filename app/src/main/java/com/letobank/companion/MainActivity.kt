package com.letobank.companion

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private enum class Screen { CAPTURE, SETTINGS, HELP }

class MainActivity : ComponentActivity() {

    /**
     * Text handed over by the system share sheet. Kept as Compose state so a
     * share that arrives while the app is already open still reaches the form.
     */
    private var pendingShare by mutableStateOf<String?>(null)

    /** Which screen is showing. Back walks Help → Settings → Capture. */
    private var screen by mutableStateOf(Screen.CAPTURE)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Syncer.schedulePeriodic(this)
        pendingShare = sharedText(intent)
        screen = if (Prefs(this).configured) Screen.CAPTURE else Screen.SETTINGS

        setContent {
            LetoBankTheme {
                BackHandler(enabled = screen != Screen.CAPTURE) {
                    screen = when (screen) {
                        Screen.HELP -> Screen.SETTINGS
                        else -> Screen.CAPTURE
                    }
                }
                when (screen) {
                    Screen.CAPTURE -> CaptureScreen(
                        sharedText = pendingShare,
                        onSharedConsumed = { pendingShare = null },
                        onOpenSettings = { screen = Screen.SETTINGS },
                    )
                    Screen.SETTINGS -> SettingsScreen(
                        onBack = { screen = Screen.CAPTURE },
                        onOpenHelp = { screen = Screen.HELP },
                    )
                    Screen.HELP -> HelpScreen(onBack = { screen = Screen.SETTINGS })
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val share = sharedText(intent)
        pendingShare = share
        // A share should show the form, wherever the user was.
        if (share != null) screen = Screen.CAPTURE
    }

    private fun sharedText(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        val body = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()
        return body?.takeIf { it.isNotEmpty() }
            ?: subject?.takeIf { it.isNotEmpty() }
    }
}
