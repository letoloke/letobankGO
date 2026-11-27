package com.letobank.companion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HelpScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val accent = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error

    var waiting by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        waiting = withContext(Dispatchers.IO) { QueueDb(context).count() }
    }

    val status = when {
        !prefs.configured -> "not configured yet"
        prefs.lastSync <= 0L && prefs.lastError.isBlank() -> "no sync attempt yet"
        prefs.lastError.isNotBlank() -> prefs.lastError
        else -> "connected"
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            TuiStatusBar(
                configured = prefs.configured,
                lastError = prefs.lastError,
                pending = waiting,
                lastSync = prefs.lastSync,
                version = BuildConfig.VERSION_NAME,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TuiLink("BACK", onBack)
                Spacer(Modifier.width(8.dp))
                Text(
                    ":: connection help",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
            }

            TuiPanel("CURRENT SETUP") {
                Text(
                    "server  ${prefs.serverUrl.ifBlank { "— not set —" }}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "token   ${if (prefs.token.isBlank()) "— not set —" else "set"}" +
                        "  ·  synced ${formatTimestamp(prefs.lastSync)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "status  $status",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (prefs.lastError.isBlank()) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        error
                    },
                )
            }

            TuiPanel("CAN'T CONNECT") {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "1. LetoBank must be running on the desktop. Its " +
                                "terminal prints the address and token, and " +
                                "Tools → Connect LetoBank GO (QR)… shows them too.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "2. The phone and the laptop must be on the same Wi-Fi. " +
                                "Guest networks often block device-to-device traffic.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "3. Allow the port through the laptop firewall (ufw):",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "sudo ufw allow 8787/tcp",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent,
                        )
                        Text(
                            "or only your own subnet:",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "sudo ufw allow from 192.168.1.0/24 to any port 8787 proto tcp",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent,
                        )
                        Text(
                            "Then come back and tap SAVE & TEST.",
                            style = MaterialTheme.typography.bodySmall,
                            color = dim,
                        )
                    }
                }
            }

            TuiPanel("CHECK THE NETWORK") {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Open this in the phone browser:",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "http://<laptop-ip>:8787/api/ping",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent,
                        )
                        Text(
                            "A JSON reply about a missing sync token means the " +
                                "phone can reach LetoBank. A timeout means a " +
                                "firewall, the wrong address, or client " +
                                "isolation on the router.",
                            style = MaterialTheme.typography.bodySmall,
                            color = dim,
                        )
                    }
                }
            }

            TuiPanel("USB ALTERNATIVE") {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "With the phone connected by USB and debugging on:",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            "adb reverse tcp:8787 tcp:8787",
                            style = MaterialTheme.typography.bodySmall,
                            color = accent,
                        )
                        Text(
                            "then set the server here to http://127.0.0.1:8787. " +
                                "This bypasses Wi-Fi isolation, but needs " +
                                "the cable.",
                            style = MaterialTheme.typography.bodySmall,
                            color = dim,
                        )
                    }
                }
            }

            TuiPanel("READING THE ERRORS") {
                Text(
                    "failed to connect … after 8000ms → firewall, wrong " +
                        "address, or the desktop is closed",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "invalid or missing sync token → re-scan the QR code or " +
                        "paste the token again",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "unknown account: … → that account was renamed or " +
                        "deleted on the desktop; tap SAVE & TEST",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    "date must be YYYY-MM-DD → a queued row is malformed",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Spacer(Modifier.width(0.dp))
        }
    }
}
