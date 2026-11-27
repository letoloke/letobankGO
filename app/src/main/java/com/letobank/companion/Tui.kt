package com.letobank.companion

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale

private val dim: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant

/** A boxed terminal panel with a title strip. */
@Composable
fun TuiPanel(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Text(
            "▌ $title",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
private fun tuiFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
    focusedLabelColor = MaterialTheme.colorScheme.primary,
    unfocusedLabelColor = dim,
    cursorColor = MaterialTheme.colorScheme.primary,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedTextColor = MaterialTheme.colorScheme.onSurface,
    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
)

/** Terminal-style text field: square, transparent, uppercase label. */
@Composable
fun TuiField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines,
        textStyle = MaterialTheme.typography.bodyLarge,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = tuiFieldColors(),
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Text field that can also pick from [options].
 *
 * Typing is the primary interaction: the dropdown is only a browser for what
 * already exists. This is what lets the user enter a new category name.
 */
@Composable
fun TuiCombo(
    label: String,
    value: String,
    options: List<String>,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                label = { Text(label) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = MaterialTheme.shapes.small,
                colors = tuiFieldColors(),
                trailingIcon = {
                    Text(
                        "▾",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable { open = true }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            )

            if (!hint.isNullOrBlank()) {
                Text(
                    hint,
                    style = MaterialTheme.typography.labelSmall,
                    color = dim,
                )
            }

            val matches = remember(value, options) {
                val typed = value.trim()
                if (typed.isEmpty()) {
                    emptyList()
                } else {
                    options
                        .filter { it.contains(typed, ignoreCase = true) }
                        .filter { !it.equals(typed, ignoreCase = true) }
                        .take(5)
                }
            }
            if (matches.isNotEmpty()) {
                Row(
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    matches.forEach { match ->
                        Text(
                            "[ $match ]",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier
                                .border(1.dp, MaterialTheme.colorScheme.outline)
                                .clickable { onValueChange(match) }
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }

        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("— none —") },
                onClick = {
                    onValueChange("")
                    open = false
                },
            )
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        onValueChange(option)
                        open = false
                    },
                )
            }
        }
    }
}

/** Square selector that opens a terminal-looking dropdown. */
@Composable
fun TuiSelector(
    label: String,
    value: String,
    options: List<String>,
    modifier: Modifier = Modifier,
    allowBlank: Boolean = false,
    blankLabel: String = "— none —",
    onSelect: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Column(
            Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline)
                .clickable { open = true }
                .padding(horizontal = 10.dp, vertical = 8.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = dim)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    value.ifBlank { blankLabel }.uppercase(Locale.US),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("▾", color = MaterialTheme.colorScheme.primary)
            }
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
                    text = { Text(option.uppercase(Locale.US)) },
                    onClick = {
                        onSelect(option)
                        open = false
                    },
                )
            }
        }
    }
}

/** `● LABEL` / `○ LABEL` toggle. */
@Composable
fun TuiTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = (if (selected) "● " else "○ ") + label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (selected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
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
            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    )
}

/** Full-width block button: filled for primary, outlined otherwise. */
@Composable
fun TuiButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
) {
    Text(
        text = "▸ $label",
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = if (primary) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.primary
        },
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.primary)
            .background(if (primary) MaterialTheme.colorScheme.primary else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
    )
}

/** Small bracketed text link, e.g. `[ SETTINGS ]`. */
@Composable
fun TuiLink(label: String, onClick: () -> Unit) {
    Text(
        "[ $label ]",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp),
    )
}

/** Bottom status line: link, outbox and last sync. */
@Composable
fun TuiStatusBar(
    configured: Boolean,
    lastError: String,
    pending: Int,
    lastSync: Long,
    version: String,
) {
    val linked = configured && lastError.isBlank() && lastSync > 0
    val linkLabel = when {
        !configured -> "○ NO LINK"
        lastError.isNotBlank() -> "! SYNC FAIL"
        linked -> "● LINK"
        else -> "○ WAIT"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            linkLabel,
            style = MaterialTheme.typography.labelSmall,
            color = when {
                !configured || lastError.isNotBlank() -> MaterialTheme.colorScheme.error
                linked -> MaterialTheme.colorScheme.secondary
                else -> dim
            },
            fontWeight = FontWeight.Bold,
        )
        Text(
            "OUTBOX $pending",
            style = MaterialTheme.typography.labelSmall,
            color = dim,
        )
        Text(
            "SYNC ${formatClock(lastSync)}",
            style = MaterialTheme.typography.labelSmall,
            color = dim,
        )
        Spacer(Modifier.weight(1f))
        Text(
            "v$version",
            style = MaterialTheme.typography.labelSmall,
            color = dim,
        )
    }
}

/** Square snackbar so transient messages match the terminal look. */
@Composable
fun TuiSnackbar(data: SnackbarData) {
    Snackbar(
        snackbarData = data,
        shape = MaterialTheme.shapes.small,
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        actionColor = MaterialTheme.colorScheme.primary,
    )
}
