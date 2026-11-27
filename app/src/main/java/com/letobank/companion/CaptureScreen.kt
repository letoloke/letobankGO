package com.letobank.companion

import android.app.DatePickerDialog
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
        snackbar.showSnackbar("Prefilled from shared text — review before saving")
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
            scope.launch { snackbar.showSnackbar("Enter an amount") }
            return
        }
        if (account.isBlank()) {
            scope.launch { snackbar.showSnackbar("Pick an account") }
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
        payee = ""
        amountText = ""
        memo = ""
        tags = ""
        number = ""
        refresh++
        scope.launch { snackbar.showSnackbar("Saved") }
        if (prefs.configured) syncNow()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState())
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "LetoBank",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "Quick capture",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onOpenSettings) { Text("Settings") }
            }

            if (!prefs.configured) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(
                        Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Not connected", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Start LetoBank on the desktop and copy the address and " +
                                "token it prints in the terminal.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Button(onClick = onOpenSettings) { Text("Connect") }
                    }
                }
            } else if (busy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }

            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = expense,
                            onClick = { expense = true },
                            label = { Text("Expense") },
                        )
                        FilterChip(
                            selected = !expense,
                            onClick = { expense = false },
                            label = { Text("Income") },
                        )
                        Spacer(Modifier.weight(1f))
                        DateButton(date = date, onDate = { date = it })
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filterAmount() },
                        label = { Text("Amount") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Selector(
                        label = "Account",
                        value = account,
                        options = meta.accounts,
                        onSelect = { account = it },
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = payee,
                            onValueChange = { payee = it },
                            label = { Text("Payee") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val suggestions = remember(payee, meta.payees) {
                            if (payee.trim().length < 2) {
                                emptyList()
                            } else {
                                meta.payees
                                    .filter { it.contains(payee.trim(), ignoreCase = true) }
                                    .take(4)
                            }
                        }
                        if (suggestions.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                suggestions.forEach { suggestion ->
                                    AssistChip(
                                        onClick = { payee = suggestion },
                                        label = { Text(suggestion) },
                                    )
                                }
                            }
                        }
                    }

                    Selector(
                        label = "Category",
                        value = category,
                        options = meta.categories,
                        onSelect = { category = it },
                        allowBlank = true,
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Selector(
                            label = "Payment",
                            value = payment,
                            options = meta.payments,
                            onSelect = { payment = it },
                            allowBlank = true,
                            modifier = Modifier.weight(1f),
                        )
                        Selector(
                            label = "Status",
                            value = statusLabel(status),
                            options = meta.statuses.map(::statusLabel),
                            onSelect = { label ->
                                status = meta.statuses.firstOrNull {
                                    statusLabel(it) == label
                                } ?: "cleared"
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = tags,
                        onValueChange = { tags = it },
                        label = { Text("Tags") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = memo,
                        onValueChange = { memo = it },
                        label = { Text("Memo") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = number,
                        onValueChange = { number = it },
                        label = { Text("Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Button(
                        onClick = { save() },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Save")
                    }
                }
            }

            if (pending.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Waiting to sync (${pending.size})",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { syncNow() }) { Text("Sync now") }
                }
                pending.forEach { item ->
                    PendingRow(item)
                }
            } else {
                Text(
                    "Nothing waiting. Everything you save is sent to LetoBank " +
                        "on this network and queued until it gets there.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Text(
                "Last sync: ${formatTimestamp(prefs.lastSync)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun PendingRow(item: Pending) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
        shape = RoundedCornerShape(12.dp),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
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
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    formatAmount(item.amount),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (item.amount > 0) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }
            item.error?.let { error ->
                Text(
                    error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun DateButton(date: String, onDate: (String) -> Unit) {
    val context = LocalContext.current
    val parsed = runCatching { LocalDate.parse(date) }.getOrDefault(LocalDate.now())
    OutlinedButton(
        onClick = {
            DatePickerDialog(
                context,
                { _, year, month, day ->
                    onDate(LocalDate.of(year, month + 1, day).toString())
                },
                parsed.year,
                parsed.monthValue - 1,
                parsed.dayOfMonth,
            ).show()
        },
    ) {
        Text(date)
    }
}

/** A labelled dropdown that stays readable on a narrow phone screen. */
@Composable
private fun Selector(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    allowBlank: Boolean = false,
    blankLabel: String = "— none —",
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
        ) {
            Column(
                Modifier.weight(1f),
                horizontalAlignment = Alignment.Start,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    value.ifBlank { blankLabel },
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text("▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (allowBlank) {
                DropdownMenuItem(
                    text = { Text(blankLabel) },
                    onClick = {
                        onSelect("")
                        open = false
                    },
                )
            }
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onSelect(option)
                        open = false
                    },
                )
            }
        }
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
