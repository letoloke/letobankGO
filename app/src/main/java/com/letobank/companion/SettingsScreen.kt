package com.letobank.companion

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()

    var url by remember { mutableStateOf(prefs.serverUrl) }
    var token by remember { mutableStateOf(prefs.token) }
    var status by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf(0) }
    var tick by remember { mutableStateOf(0) }

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val contents = result.contents
        if (contents == null) return@rememberLauncherForActivityResult
        val pairing = Pairing.parse(contents)
        if (pairing == null) {
            failed = true
            status = "That QR code is not a LetoBank pairing code."
            return@rememberLauncherForActivityResult
        }
        url = pairing.serverUrl
        token = pairing.token
        prefs.serverUrl = pairing.serverUrl
        prefs.token = pairing.token
        failed = false
        status = "QR scanned. Tap Save & test to connect."
    }

    LaunchedEffect(tick) {
        waiting = withContext(Dispatchers.IO) { QueueDb(context).count() }
    }

    fun store() {
        prefs.serverUrl = url
        prefs.token = token
    }

    fun test() {
        store()
        scope.launch {
            busy = true
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val client = SyncClient(prefs.serverUrl, prefs.token)
                    val ping = client.ping()
                    val raw = client.metaRaw()
                    val meta = Meta.parse(raw)
                    if (meta != null) {
                        prefs.metaJson = raw
                        prefs.lastSync = System.currentTimeMillis()
                    }
                    val accounts = meta?.accounts?.size ?: 0
                    "Connected to ${ping.optString("app")} " +
                        "${ping.optString("version")} — $accounts accounts"
                }
            }
            busy = false
            failed = result.isFailure
            status = result.getOrElse { "Failed: ${it.message}" }
            tick++
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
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
                TextButton(onClick = onBack) { Text("Back") }
                Text(
                    "Settings",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            Text(
                "On the desktop open Tools → Connect LetoBank GO (QR)… and " +
                    "scan the code here. You can also paste the address and " +
                    "token printed in the terminal. Both devices must be on " +
                    "the same network.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedButton(
                onClick = {
                    val options = ScanOptions()
                        .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                        .setPrompt("Scan the LetoBank QR code")
                        .setBeepEnabled(false)
                        .setOrientationLocked(false)
                    scanLauncher.launch(options)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Scan QR code")
            }

            OutlinedTextField(
                value = url,
                onValueChange = { url = it },
                label = { Text("Server address") },
                placeholder = { Text("http://192.168.1.10:8787") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = token,
                onValueChange = { token = it },
                label = { Text("Token") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { test() }) { Text("Save & test") }
                OutlinedButton(
                    onClick = {
                        store()
                        failed = false
                        status = "Saved"
                    },
                ) { Text("Save") }
            }

            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            status?.let { message ->
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (failed) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

            Text("Outbox", style = MaterialTheme.typography.titleMedium)
            Text(
                "$waiting transaction(s) waiting",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                "Last sync: ${formatTimestamp(prefs.lastSync)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
