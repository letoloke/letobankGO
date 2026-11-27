package com.letobank.companion

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

@Composable
fun CaptureScreen(
    sharedText: String?,
    onSharedConsumed: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }
    val meta = remember(prefs.metaJson) { prefs.meta }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val dim = MaterialTheme.colorScheme.onSurfaceVariant

    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var account by remember { mutableStateOf("") }
    var payee by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var expense by remember { mutableStateOf(true) }
    var memo by remember { mutableStateOf("") }
    var payment by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    var tags by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("cleared") }

    var pending by remember { mutableStateOf(emptyList<Pending>()) }
    var refresh by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(meta.accounts) {
        if (account.isBlank()) account = meta.accounts.firstOrNull().orEmpty()
    }
    LaunchedEffect(refresh) {
        pending = QueueDb(context).pending()
    }
    LaunchedEffect(Unit) {
        if (prefs.configured) {
            busy = true
            val outcome = Syncer.syncNow(context)
            busy = false
            refresh++
            if (!outcome.ok) snackbar.showSnackbar(outcome.message)
        }
    }
    LaunchedEffect(sharedText) {
        if (sharedText.isNullOrBlank()) return@LaunchedEffect
        val draft = ShareParser.parse(sharedText)
        if (draft.amount.isNotBlank()) amountText = draft.amount
        if (draft.payee.isNotBlank()) payee = draft.payee
        if (draft.memo.isNotBlank()) memo = draft.memo
        expense = draft.expense
        onSharedConsumed()
        snackbar.showSnackbar("prefilled from shared text — review before saving")
    }

    fun syncNow() {
        scope.launch {
            busy = true
            val outcome = Syncer.syncNow(context)
            busy = false
            refresh++
            snackbar.showSnackbar(outcome.message)
        }
    }

    fun save() {
        val amount = amountText.trim().replace(',', '.').toDoubleOrNull()
        if (amount == null || amount == 0.0) {
            scope.launch { snackbar.showSnackbar("enter an amount") }
            return
        }
        if (account.isBlank()) {
            scope.launch { snackbar.showSnackbar("pick an account") }
            return
        }
        val signed = if (expense) -abs(amount) else abs(amount)
        QueueDb(context).add(
            Pending(
                uuid = UUID.randomUUID().toString().replace("-", ""),
                date = date,
                account = account,
                payee = payee.trim(),
                category = category.trim(),
                amount = roundMoney(signed),
                memo = memo.trim(),
                payment = payment,
                number = number.trim(),
                tags = tags.trim(),
                status = status,
                createdAt = System.currentTimeMillis(),
                attempts = 0,
                error = null,
            ),
        )
        // Reset the form for the next capture. Date and account stay, since
        // consecutive entries usually share them.
        payee = ""
        amountText = ""
        category = ""
        memo = ""
        tags = ""
        number = ""
        payment = ""
        status = "cleared"
        refresh++
        scope.launch { snackbar.showSnackbar("saved to outbox") }
        if (prefs.configured) syncNow()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) { TuiSnackbar(it) } },
        bottomBar = {
            TuiStatusBar(
                configured = prefs.configured,
                lastError = prefs.lastError,
                pending = pending.size,
                lastSync = prefs.lastSync,
                version = BuildConfig.VERSION_NAME,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp)
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Spacer(Modifier.height(4.dp))
            Header(onOpenSettings)

            if (!prefs.configured) {
                TuiPanel("CONNECTION") {
                    Text("no server configured", color = MaterialTheme.colorScheme.error)
                    Text(
                        "run LetoBank on the desktop and copy the address + token " +
                            "it prints in the terminal",
                        style = MaterialTheme.typography.bodySmall,
                        color = dim,
                    )
                    TuiButton("OPEN SETTINGS", onOpenSettings)
                }
            }

            if (prefs.configured && prefs.lastError.isNotBlank()) {
                TuiPanel("SYNC PROBLEM") {
                    Text(
                        prefs.lastError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        "LetoBank may be closed, on another network, or the " +
                            "token may be wrong. Saved captures stay in the " +
                            "outbox until this clears.",
                        style = MaterialTheme.typography.bodySmall,
                        color = dim,
                    )
                }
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

            TuiPanel("NEW TRANSACTION") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TuiTab("EXPENSE", expense) { expense = true }
                    TuiTab("INCOME", !expense) { expense = false }
                    Spacer(Modifier.weight(1f))
                    DateChip(date) { date = it }
                }

                TuiField(
                    "AMOUNT",
                    amountText,
                    { amountText = it.filterAmount() },
                    keyboardType = KeyboardType.Decimal,
                )
                TuiSelector("ACCOUNT", account, meta.accounts) { account = it }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TuiField("PAYEE", payee, { payee = it })
                    val suggestions = remember(payee, meta.payees) {
                        if (payee.trim().length < 2) {
                            emptyList()
                        } else {
                            meta.payees
                                .filter { it.contains(payee.trim(), ignoreCase = true) }
                                .filter { !it.equals(payee.trim(), ignoreCase = true) }
                                .take(4)
                        }
                    }
                    if (suggestions.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            suggestions.forEach { suggestion ->
                                Text(
                                    "[ ${suggestion.uppercase(Locale.US)} ]",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .border(1.dp, MaterialTheme.colorScheme.outline)
                                        .clickable { payee = suggestion }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }

                TuiCombo(
                    "CATEGORY",
                    category,
                    meta.categories,
                    { category = it },
                    hint = "type a name — 'Parent : Child' creates a subcategory",
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TuiSelector(
                        "PAYMENT",
                        payment,
                        meta.payments,
                        modifier = Modifier.weight(1f),
                        allowBlank = true,
                    ) { payment = it }
                    TuiSelector(
                        "STATUS",
                        statusLabel(status),
                        meta.statuses.map(::statusLabel),
                        modifier = Modifier.weight(1f),
                    ) { label ->
                        status = meta.statuses.firstOrNull {
                            statusLabel(it) == label
                        } ?: "cleared"
                    }
                }

                TuiField("TAGS", tags, { tags = it })
                if (meta.tags.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        meta.tags.forEach { tag ->
                            val selected = tags.split(',')
                                .map { it.trim() }
                                .any { it.equals(tag, ignoreCase = true) }
                            Text(
                                "[$tag]",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        },
                                    )
                                    .background(
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.Transparent
                                        },
                                    )
                                    .clickable { tags = toggleTag(tags, tag) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                TuiField("MEMO", memo, { memo = it }, singleLine = false, minLines = 2)
                TuiField("NUMBER", number, { number = it })

                TuiButton("SAVE", ::save)
            }

            if (pending.isNotEmpty()) {
                TuiPanel("OUTBOX · ${pending.size}") {
                    pending.forEach { item -> PendingRow(item) }
                    TuiButton("SYNC NOW", ::syncNow, primary = false)
                }
            } else {
                Text(
                    ":: outbox empty — captures sync automatically",
                    style = MaterialTheme.typography.bodySmall,
                    color = dim,
                )
            }

            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Header(onOpenSettings: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.weight(1f)) {
            Row {
                Text(
                    "LETOBANK",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    " GO",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            Text(
                ":: quick capture · v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TuiLink("SETTINGS", onOpenSettings)
    }
}

@Composable
private fun DateChip(date: String, onDate: (String) -> Unit) {
    val context = LocalContext.current
    val parsed = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
    Column(
        Modifier
            .border(1.dp, MaterialTheme.colorScheme.outline)
            .clickable {
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        onDate(LocalDate.of(year, month + 1, day).toString())
                    },
                    parsed.year,
                    parsed.monthValue - 1,
                    parsed.dayOfMonth,
                ).show()
            }
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(
            "DATE",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(date, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PendingRow(item: Pending) {
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "▸ ",
                style = MaterialTheme.typography.bodyLarge,
                color = if (item.error != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                },
            )
            Column(Modifier.weight(1f)) {
                Text(
                    item.payee.ifBlank { item.category.ifBlank { "(no payee)" } },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOf(item.date, item.account, item.category)
                        .filter { it.isNotBlank() }
                        .joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = dim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                formatAmount(item.amount),
                style = MaterialTheme.typography.bodyLarge,
                color = if (item.amount > 0) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
        item.error?.let { error ->
            Text(
                "! $error",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
    }
}

private fun String.filterAmount(): String {
    val cleaned = filter { it.isDigit() || it == '.' || it == ',' }.replace(',', '.')
    val firstDot = cleaned.indexOf('.')
    if (firstDot < 0) return cleaned
    return cleaned.substring(0, firstDot + 1) +
        cleaned.substring(firstDot + 1).replace(".", "")
}

private fun roundMoney(value: Double): Double = Math.round(value * 100.0) / 100.0

private fun toggleTag(current: String, tag: String): String {
    val parts = current.split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
    val present = parts.any { it.equals(tag, ignoreCase = true) }
    val next = if (present) {
        parts.filterNot { it.equals(tag, ignoreCase = true) }
    } else {
        parts + tag
    }
    return next.joinToString(",")
}

private fun statusLabel(value: String): String = when (value) {
    "none" -> "None"
    "cleared" -> "Cleared"
    "reconciled" -> "Reconciled"
    "remind" -> "Remind"
    "flagged" -> "Flagged"
    "voided" -> "Voided"
    else -> value.replaceFirstChar { it.uppercase() }
}

private fun formatAmount(amount: Double): String =
    String.format(Locale.US, "%s%.2f", if (amount < 0) "-" else "+", abs(amount))
