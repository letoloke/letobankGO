package com.letobank.companion

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Syncer.schedulePeriodic(this)

        val startOnSettings = !Prefs(this).configured

        setContent {
            LetoBankTheme {
                var onSettings by remember { mutableStateOf(startOnSettings) }
                if (onSettings) {
                    SettingsScreen(onBack = { onSettings = false })
                } else {
                    CaptureScreen(onOpenSettings = { onSettings = true })
                }
            }
        }
    }
}
