package com.letobank.companion

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
fun SettingsScreen(onBack: () -> Unit, onOpenHelp: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val scope = rememberCoroutineScope()
    val dim = MaterialTheme.colorScheme.onSurfaceVariant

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
            status = "that QR code is not a LetoBank pairing code"
            return@rememberLauncherForActivityResult
        }
        url = pairing.serverUrl
        token = pairing.token
        prefs.serverUrl = pairing.serverUrl
        prefs.token = pairing.token
        failed = false
        status = "QR scanned — tap SAVE & TEST to connect"
    }

    LaunchedEffect(tick) {
        waiting = withContext(Dispatchers.IO) { QueueDb(context).count() }
    }

    fun store() {
        prefs.serverUrl = url
        prefs.token = token
    }

    fun launchScanner() {
        val options = ScanOptions()
            .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
            .setPrompt("scan the LetoBank pairing code")
            .setBeepEnabled(false)
            .setOrientationLocked(false)
        scanLauncher.launch(options)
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
                    val categories = meta?.categories?.size ?: 0
                    val payees = meta?.payees?.size ?: 0
                    "ok: ${ping.optString("app")} ${ping.optString("version")} — " +
                        "$accounts accounts, $categories categories, $payees payees"
                }
            }
            busy = false
            failed = result.isFailure
            status = result.getOrElse { "fail: ${it.message}" }
            prefs.lastError = if (failed) {
                result.exceptionOrNull()?.message ?: "connection failed"
            } else {
                ""
            }
            tick++
        }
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
                    ":: config",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                "on the desktop open Tools → Connect LetoBank GO (QR)… and " +
                    "scan the code here. you can also paste the address and " +
                    "token printed in the terminal. both devices must be on " +
                    "the same network.",
                style = MaterialTheme.typography.bodySmall,
                color = dim,
            )

            TuiPanel("CONNECTION") {
                TuiButton("SCAN QR CODE", { launchScanner() }, primary = false)

                TuiField(
                    "SERVER",
                    url,
                    { url = it },
                    keyboardType = KeyboardType.Uri,
                )
                TuiField("TOKEN", token, { token = it })

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TuiButton(
                        "SAVE & TEST",
                        { test() },
                        Modifier.weight(1f),
                    )
                    TuiButton(
                        "SAVE",
                        {
                            store()
                            failed = false
                            status = "saved"
                        },
                        Modifier.weight(1f),
                        primary = false,
                    )
                }

                if (busy) {
                    LinearProgressIndicator(
                        Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                }

                status?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (failed) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                    )
                }

                TuiButton("CONNECTION HELP", onOpenHelp, primary = false)
            }

            TuiPanel("REFERENCE DATA") {
                val meta = prefs.meta
                Text(
                    "accounts ${meta.accounts.size} · categories ${meta.categories.size}",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "payees ${meta.payees.size} · tags ${meta.tags.size} · " +
                        "payments ${meta.payments.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = dim,
                )
                if (meta.accounts.isEmpty()) {
                    Text(
                        "none yet — tap SAVE & TEST",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (prefs.lastError.isNotBlank()) {
                    Text(
                        "last error: ${prefs.lastError}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            TuiPanel("OUTBOX") {
                Text(
                    "waiting: $waiting",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "last sync: ${formatTimestamp(prefs.lastSync)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = dim,
                )
            }
        }
    }
}
