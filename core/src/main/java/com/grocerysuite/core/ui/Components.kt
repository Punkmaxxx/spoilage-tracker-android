package com.grocerysuite.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grocerysuite.core.model.ConflictInfo
import com.grocerysuite.core.model.ExpiryState
import com.grocerysuite.core.model.ExpiryTone
import com.grocerysuite.core.model.Product

/**
 * Tracks whether any app text field currently holds focus. HID capture is
 * disabled while a field is focused so scanner digits do not leak into notes,
 * quantities, dates or search while still allowing hardware scanner input on
 * scanner screens (web parity: ignore INPUT/TEXTAREA/SELECT targets).
 */
object FieldFocus {
    var focused by mutableStateOf(false)

    fun clear() {
        focused = false
    }
}

@Composable
fun GroceryTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    placeholder: String? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    maxLines: Int = if (singleLine) 1 else 5
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.onFocusChanged { state ->
            FieldFocus.focused = state.isFocused
        },
        enabled = enabled,
        label = { Text(label) },
        placeholder = if (placeholder != null) {
            { Text(placeholder) }
        } else {
            null
        },
        supportingText = if (supportingText != null) {
            { Text(supportingText) }
        } else {
            null
        },
        isError = isError,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        singleLine = singleLine,
        maxLines = maxLines,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon
    )
}

@Composable
fun Pill(
    text: String,
    background: Color,
    foreground: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = background
    ) {
        Text(
            text = text,
            color = foreground,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ExpiryPill(expiry: ExpiryState, modifier: Modifier = Modifier) {
    val (bg, fg) = when (expiry.tone) {
        ExpiryTone.RED -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
        ExpiryTone.ORANGE -> Color(0xFFFFEDD5) to Color(0xFF9A3412)
        ExpiryTone.YELLOW -> Color(0xFFFEF9C3) to Color(0xFF854D0E)
        ExpiryTone.GREEN -> Color(0xFFDCFCE7) to Color(0xFF166534)
        ExpiryTone.NEUTRAL -> Color(0xFFE2E8F0) to Color(0xFF334155)
    }
    Pill(expiry.label, bg, fg, modifier)
}

@Composable
fun LookupPill(product: Product, modifier: Modifier = Modifier) {
    if (product.identified) {
        val label = if (product.manuallyPopulated) "Manual" else "Found"
        Pill(label, Color(0xFFDCFCE7), Color(0xFF166534), modifier)
    } else {
        Pill("Not found", Color(0xFFFEF3C7), Color(0xFF92400E), modifier)
    }
}

enum class BannerTone { INFO, WARN, ERROR, SUCCESS }

@Composable
fun ToneBanner(
    text: String,
    modifier: Modifier = Modifier,
    tone: BannerTone = BannerTone.WARN,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val (bg, fg) = when (tone) {
        BannerTone.INFO -> Color(0xFFDBEAFE) to Color(0xFF1E3A8A)
        BannerTone.WARN -> Color(0xFFFFEDD5) to Color(0xFF9A3412)
        BannerTone.ERROR -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
        BannerTone.SUCCESS -> Color(0xFFDCFCE7) to Color(0xFF166534)
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = text,
            color = fg,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                colors = ButtonDefaults.textButtonColors(contentColor = fg),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(actionLabel, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun ThinDivider(modifier: Modifier = Modifier) {
    Divider(modifier = modifier, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier, message: String = "Loading…") {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(12.dp))
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(title: String, subtitle: String = "", modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    dismissLabel: String = "Cancel",
    destructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (destructive) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
    )
}

@Composable
fun ConflictDialog(
    conflict: ConflictInfo,
    onKeep: () -> Unit,
    onForce: () -> Unit,
    onDismiss: () -> Unit = onKeep
) {
    val details = buildString {
        append(conflict.message)
        if (conflict.conflicts.isNotEmpty()) {
            append("\n")
            for (c in conflict.conflicts) {
                append("\n• ${c.label}: yours ${c.baseValue} → now ${c.currentValue}")
                if (c.updatedBy.isNotBlank()) append(" (by ${c.updatedBy})")
            }
        }
        conflict.product?.let { p ->
            append("\n\nServer row: ${p.title.ifBlank { p.upc }}")
            append("\nQty ${p.quantityOnHand} · Shelf ${p.shelfStock} · Back ${p.backStock}")
            if (p.updatedBy.isNotBlank()) append(" · by ${p.updatedBy}")
        }
        conflict.entry?.let { e ->
            append("\n\nServer entry #${e.id}: ${e.title.ifBlank { e.upc }}")
            append("\nExpires ${e.expirationDate} · ${e.location} · qty ${e.quantity} · thrown ${e.thrownAway}")
            if (e.updatedBy.isNotBlank()) append(" · by ${e.updatedBy}")
        }
        if (conflict.updatedBy.isNotBlank() && conflict.conflicts.isEmpty() && conflict.product == null && conflict.entry == null) {
            append("\nChanged by ${conflict.updatedBy}.")
        }
        append("\n\nKeep the server version or overwrite it with your change?")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Changed on another device") },
        text = {
            Column(modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                Text(details)
            }
        },
        confirmButton = {
            Button(
                onClick = onForce,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) { Text("Overwrite") }
        },
        dismissButton = { TextButton(onClick = onKeep) { Text("Keep server") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroceryTopBar(
    title: String,
    subtitle: String? = null,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface
        )
    )
}

@Composable
fun ThemeSelector(mode: ThemeMode, onChange: (ThemeMode) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ThemeMode.values().forEach { m ->
            val label = when (m) {
                ThemeMode.SYSTEM -> "System"
                ThemeMode.LIGHT -> "Light"
                ThemeMode.DARK -> "Dark"
            }
            if (m == mode) {
                Button(
                    onClick = { onChange(m) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) { Text(label, fontSize = 12.sp) }
            } else {
                OutlinedButton(
                    onClick = { onChange(m) },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp)
                ) { Text(label, fontSize = 12.sp) }
            }
        }
    }
}

@Composable
fun SettingsDialog(
    username: String,
    role: String,
    appVersion: String,
    initialBaseUrl: String,
    themeMode: ThemeMode,
    pendingCount: Int,
    onDismiss: () -> Unit,
    onSave: (ThemeMode, String) -> Unit,
    onSyncNow: () -> Unit,
    onLogout: () -> Unit,
    extraContent: @Composable ColumnScope.() -> Unit = {}
) {
    var baseUrl by remember { mutableStateOf(initialBaseUrl) }
    var theme by remember { mutableStateOf(themeMode) }
    var confirmLogout by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Settings") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Signed in as $username ($role)",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Version $appVersion",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ThinDivider()
                GroceryTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = "Server URL",
                    modifier = Modifier.fillMaxWidth(),
                    supportingText = "Change requires signing in again"
                )
                Text("Theme", style = MaterialTheme.typography.labelMedium)
                ThemeSelector(theme) { theme = it }
                ThinDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        if (pendingCount > 0) "$pendingCount queued change(s) waiting to sync" else "All changes synced",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onSyncNow,
                        enabled = pendingCount > 0,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) { Text("Sync now", fontSize = 12.sp) }
                }
                extraContent()
                ThinDivider()
                OutlinedButton(
                    onClick = { confirmLogout = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Sign out") }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(theme, baseUrl.trim()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
    if (confirmLogout) {
        ConfirmDialog(
            title = "Sign out?",
            message = if (pendingCount > 0) {
                "You have $pendingCount queued change(s). Signing out discards them.\n\nSign out anyway?"
            } else {
                "Sign out of this account? The tablet cache will be cleared."
            },
            confirmLabel = "Sign out",
            destructive = true,
            onConfirm = {
                confirmLogout = false
                onLogout()
            },
            onDismiss = { confirmLogout = false }
        )
    }
}

@Composable
fun IconBanner(tone: BannerTone, text: String, modifier: Modifier = Modifier) {
    val (bg, fg) = when (tone) {
        BannerTone.INFO -> Color(0xFFDBEAFE) to Color(0xFF1E3A8A)
        BannerTone.WARN -> Color(0xFFFFEDD5) to Color(0xFF9A3412)
        BannerTone.ERROR -> Color(0xFFFEE2E2) to Color(0xFF991B1B)
        BannerTone.SUCCESS -> Color(0xFFDCFCE7) to Color(0xFF166534)
    }
    val icon = when (tone) {
        BannerTone.SUCCESS -> Icons.Default.Check
        BannerTone.ERROR, BannerTone.WARN -> Icons.Default.Warning
        BannerTone.INFO -> Icons.Default.Info
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(bg, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        Text(text, color = fg, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}
