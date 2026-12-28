package com.grocerysuite.spoilage

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grocerysuite.core.GroceryCore
import com.grocerysuite.core.model.EntryLot
import com.grocerysuite.core.model.ExpiryState
import com.grocerysuite.core.model.ExpiryTone
import com.grocerysuite.core.model.GroupedEntry
import com.grocerysuite.core.model.MetaInfo
import com.grocerysuite.core.model.Permissions
import com.grocerysuite.core.model.ReferenceProduct
import com.grocerysuite.core.model.SessionInfo
import com.grocerysuite.core.model.buildReportText
import com.grocerysuite.core.model.dayBuckets
import com.grocerysuite.core.model.groupEntries
import com.grocerysuite.core.model.parseExpiryState
import com.grocerysuite.core.model.redFlagItems
import com.grocerysuite.core.scanner.HidCapture
import com.grocerysuite.core.ui.AuthActions
import com.grocerysuite.core.ui.BannerTone
import com.grocerysuite.core.ui.CameraScannerScreen
import com.grocerysuite.core.ui.ConfirmDialog
import com.grocerysuite.core.ui.ConflictDialog
import com.grocerysuite.core.ui.EmptyState
import com.grocerysuite.core.ui.ExpiryPill
import com.grocerysuite.core.ui.FieldFocus
import com.grocerysuite.core.ui.GroceryTextField
import com.grocerysuite.core.ui.GroceryTopBar
import com.grocerysuite.core.ui.LoadingBox
import com.grocerysuite.core.ui.Pill
import com.grocerysuite.core.ui.SettingsDialog
import com.grocerysuite.core.ui.ThinDivider
import com.grocerysuite.core.ui.ToneBanner
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpoilageApp(session: SessionInfo, actions: AuthActions) {
    val context = LocalContext.current
    val core = remember { GroceryCore.get(context) }
    val vm: SpoilageViewModel = viewModel()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val online by core.network.online.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCamera by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showGroupDialog by rememberSaveable { mutableStateOf(false) }
    var scanMode by rememberSaveable { mutableStateOf("delivery") }
    var editingLot by remember { mutableStateOf<EntryLot?>(null) }
    var throwingLot by remember { mutableStateOf<EntryLot?>(null) }
    var deletingLot by remember { mutableStateOf<EntryLot?>(null) }
    var auditGroup by remember { mutableStateOf<GroupedEntry?>(null) }
    var showReport by remember { mutableStateOf(false) }
    var reportText by remember { mutableStateOf("") }

    LaunchedEffect(session.user?.username, session.aisles) {
        vm.bind(session)
    }

    LaunchedEffect(ui.message) {
        ui.message?.let { message ->
            snackbarHostState.showSnackbar(message)
            vm.clearMessage()
        }
    }

    LaunchedEffect(ui.selectedKey) {
        if (ui.selectedKey == null) showGroupDialog = false
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            vm.setExpiryAlertsEnabled(true)
            ExpiryAlerts.setEnabled(context, true)
            scope.launch { snackbarHostState.showSnackbar("Expiry alerts enabled.") }
        } else {
            scope.launch { snackbarHostState.showSnackbar("Notification permission denied — expiry alerts stay off.") }
        }
    }
    val enableExpiryAlerts: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.setExpiryAlertsEnabled(true)
            ExpiryAlerts.setEnabled(context, true)
        }
    }
    val disableExpiryAlerts: () -> Unit = {
        vm.setExpiryAlertsEnabled(false)
        ExpiryAlerts.setEnabled(context, false)
    }

    val permissions = session.permissions
    val canWrite = permissions.canWriteSpoilage
    val canDelete = permissions.canDeleteSpoilage
    val canAudit = permissions.canAuditStock
    val anyDialogOpen = showSettings || ui.conflict != null || ui.historyOpen || ui.scanProduct != null ||
        editingLot != null || throwingLot != null || deletingLot != null || auditGroup != null ||
        showReport || showGroupDialog
    val scannerActive = !showCamera && !anyDialogOpen && !FieldFocus.focused

    DisposableEffect(scannerActive) {
        HidCapture.enabled = scannerActive
        HidCapture.reset()
        onDispose { HidCapture.enabled = false }
    }
    DisposableEffect(Unit) {
        HidCapture.onCode = { code -> vm.handleScan(code) }
        onDispose { HidCapture.onCode = null }
    }

    if (showCamera) {
        CameraScannerScreen(
            title = "Spoilage Tracker — scan",
            onCode = { code ->
                showCamera = false
                vm.handleScan(code)
            },
            onClose = { showCamera = false }
        )
        return
    }

    val groups = ui.groups
    val filtered = remember(groups, ui.search, ui.filter) {
        filterGroups(groups, ui.search, ui.filter)
    }
    val selectedGroup = ui.selectedKey?.let { key -> groups.firstOrNull { it.key == key } }
    val statsText = "${groups.size} entries · ${ui.totalRemaining} units"
    val subtitle = listOfNotNull(
        session.user?.displayName?.takeIf { it.isNotBlank() } ?: session.user?.username,
        session.user?.role,
        statsText,
        ui.meta.today
    ).joinToString(" · ")

    Scaffold(
        topBar = {
            GroceryTopBar(
                title = "Spoilage Tracker",
                subtitle = subtitle,
                actions = {
                    IconButton(onClick = {
                        reportText = buildReportText(ui.groups, ui.meta, ui.redFlags)
                        showReport = true
                    }) { Icon(Icons.Default.List, contentDescription = "7-day report") }
                    IconButton(onClick = { vm.openHistory() }) {
                        Icon(Icons.Default.History, contentDescription = "Undo history")
                    }
                    IconButton(onClick = { vm.refresh() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding).imePadding()) {
            if (ui.loading && ui.entries.isEmpty()) {
                LoadingBox(message = "Loading spoilage entries…")
            } else if (ui.error != null && ui.entries.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    ToneBanner(ui.error ?: "Could not load spoilage entries.", tone = BannerTone.ERROR)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.refresh() }) { Text("Retry") }
                        OutlinedButton(onClick = { showSettings = true }) { Text("Settings") }
                    }
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val wide = maxWidth >= 840.dp
                    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        Spacer(Modifier.height(6.dp))
                        if (!online) {
                            ToneBanner(
                                text = "Offline — showing cached data; check-ins and notes queue for sync.",
                                tone = BannerTone.WARN,
                                actionLabel = if (ui.pendingCount > 0) "Sync ${ui.pendingCount}" else null,
                                onAction = if (ui.pendingCount > 0) ({ vm.syncNow() }) else null,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        } else if (ui.pendingCount > 0) {
                            ToneBanner(
                                text = "${ui.pendingCount} change(s) queued to sync.",
                                tone = BannerTone.WARN,
                                actionLabel = "Sync now",
                                onAction = { vm.syncNow() },
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        ui.error?.let { err ->
                            ToneBanner(
                                text = err,
                                tone = BannerTone.ERROR,
                                actionLabel = "Retry",
                                onAction = { vm.refresh() },
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        SpoilageScanBar(
                            mode = scanMode,
                            onModeChange = { scanMode = it },
                            canWrite = canWrite,
                            onScan = { vm.handleScan(it) },
                            onCamera = { showCamera = true }
                        )
                        Spacer(Modifier.height(6.dp))
                        SpoilageDashboard(
                            ui = ui,
                            onViewReport = {
                                reportText = buildReportText(ui.groups, ui.meta, ui.redFlags)
                                showReport = true
                            }
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GroceryTextField(
                                value = ui.search,
                                onValueChange = { vm.setSearch(it) },
                                label = "Search entries",
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                leadingIcon = {
                                    Icon(Icons.Default.List, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                trailingIcon = if (ui.search.isNotBlank()) {
                                    {
                                        IconButton(onClick = { vm.setSearch("") }) {
                                            Icon(Icons.Default.Clear, contentDescription = "Clear search")
                                        }
                                    }
                                } else {
                                    null
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EntryFilter.values().forEach { filter ->
                                FilterChip(
                                    selected = ui.filter == filter,
                                    onClick = { vm.setFilter(filter) },
                                    label = { Text(filter.label, fontSize = 12.sp) }
                                )
                            }
                            Text(
                                "${filtered.size} / ${groups.size}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (ui.search.isNotBlank() || ui.filter != EntryFilter.ALL) {
                                TextButton(onClick = {
                                    vm.setSearch("")
                                    vm.setFilter(EntryFilter.ALL)
                                }) { Text("Clear filters") }
                            }
                        }
                        if (ui.refreshing || ui.busy) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp))
                        }
                        if (wide) {
                            Row(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                SpoilageListCard(
                                    groups = filtered,
                                    selectedKey = ui.selectedKey,
                                    onSelect = { vm.selectGroup(it.key) },
                                    modifier = Modifier.weight(1.05f).fillMaxHeight()
                                )
                                Surface(
                                    modifier = Modifier.weight(0.95f).fillMaxHeight(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 1.dp
                                ) {
                                    if (selectedGroup != null) {
                                        SpoilageDetailPane(
                                            group = selectedGroup,
                                            permissions = permissions,
                                            onEditLot = { editingLot = it },
                                            onThrowLot = { throwingLot = it },
                                            onDeleteLot = { deletingLot = it },
                                            onAudit = { auditGroup = selectedGroup },
                                            onSaveNote = { note -> vm.setNote(selectedGroup.upc, selectedGroup.expirationDate, note) }
                                        )
                                    } else {
                                        EmptyState(
                                            title = "Select an entry",
                                            subtitle = "Tap a row to see lots, notes, throw-away and audit actions."
                                        )
                                    }
                                }
                            }
                        } else {
                            SpoilageListCard(
                                groups = filtered,
                                selectedKey = ui.selectedKey,
                                onSelect = {
                                    vm.selectGroup(it.key)
                                    showGroupDialog = true
                                },
                                modifier = Modifier.fillMaxWidth().weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            username = session.user?.let { u -> u.displayName.ifBlank { u.username } } ?: "user",
            role = session.user?.role ?: "",
            appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            initialBaseUrl = core.baseUrl(),
            themeMode = actions.themeMode(),
            pendingCount = ui.pendingCount,
            onDismiss = { showSettings = false },
            onSave = { theme, url ->
                actions.setThemeMode(theme)
                if (url.trim() != core.baseUrl()) {
                    core.setBaseUrl(url)
                    showSettings = false
                    actions.logout()
                } else {
                    showSettings = false
                }
            },
            onSyncNow = { vm.syncNow() },
            onLogout = {
                showSettings = false
                actions.logout()
            },
            extraContent = {
                ThinDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Expiry alerts", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Local notification for expiring units and red-flag items",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = ui.expiryAlertsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled) enableExpiryAlerts() else disableExpiryAlerts()
                        }
                    )
                }
            }
        )
    }

    ui.conflict?.let { conflict ->
        ConflictDialog(
            conflict = conflict,
            onKeep = { vm.keepConflict() },
            onForce = { vm.forceConflict() },
            onDismiss = { vm.keepConflict() }
        )
    }

    // --- scanned product flows -------------------------------------------------

    ui.scanProduct?.let { product ->
        if (scanMode == "inventory") {
            InventoryCheckDialog(
                product = product,
                today = ui.meta.today,
                existingEntries = ui.entries.filter { it.upc == product.upc },
                onDismiss = { vm.clearScanProduct() },
                onSubmit = { location, lots, onDone ->
                    vm.submitInventoryCheck(product.upc, location, lots, onDone)
                }
            )
        } else {
            DeliveryEntryDialog(
                product = product,
                today = ui.meta.today,
                onDismiss = { vm.clearScanProduct() },
                onSubmit = { date, qty, location, note, onDone ->
                    vm.createEntry(product.upc, date, qty, location, null, note, onDone)
                }
            )
        }
    }

    if (showGroupDialog && selectedGroup != null) {
        Dialog(
            onDismissRequest = {
                showGroupDialog = false
                vm.selectGroup(null)
            },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(0.92f).fillMaxHeight(0.88f),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp
            ) {
                SpoilageDetailPane(
                    group = selectedGroup,
                    permissions = permissions,
                    onEditLot = { editingLot = it },
                    onThrowLot = { throwingLot = it },
                    onDeleteLot = { deletingLot = it },
                    onAudit = { auditGroup = selectedGroup },
                    onSaveNote = { note -> vm.setNote(selectedGroup.upc, selectedGroup.expirationDate, note) }
                )
            }
        }
    }

    editingLot?.let { entry ->
        EditLotDialog(
            entry = entry,
            onDismiss = { editingLot = null },
            onSave = { changed, baseFields ->
                vm.patchEntry(entry, changed, baseFields)
                editingLot = null
            }
        )
    }

    throwingLot?.let { entry ->
        ThrowAwayDialog(
            entry = entry,
            onDismiss = { throwingLot = null },
            onSave = { units ->
                val changed = JSONObject().put("thrown_away", units)
                val baseFields = JSONObject().put("thrown_away", entry.thrownAway)
                vm.patchEntry(entry, changed, baseFields)
                throwingLot = null
            }
        )
    }

    deletingLot?.let { entry ->
        ConfirmDialog(
            title = "Delete entry #${entry.id}?",
            message = "${entry.title.ifBlank { entry.upc }}\nExpires ${entry.expirationDate} · ${entry.location} · qty ${entry.quantity}\nUPC ${entry.upc}\n\nThis soft-deletes this lot (admin/manager) and can be undone via history.",
            confirmLabel = "Delete",
            destructive = true,
            onConfirm = {
                vm.deleteEntry(entry)
                deletingLot = null
            },
            onDismiss = { deletingLot = null }
        )
    }

    auditGroup?.let { group ->
        AuditStockDialog(
            group = group,
            onDismiss = { auditGroup = null },
            onSubmit = { shelf, backstock, onDone ->
                vm.auditStock(group.upc, group.expirationDate, shelf, backstock) { ok, err ->
                    onDone(ok, err)
                    if (ok) auditGroup = null
                }
            }
        )
    }

    if (showReport) {
        AlertDialog(
            onDismissRequest = { showReport = false },
            title = { Text("Spoilage report") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())
                ) {
                    Text(reportText.ifBlank { "No report data." }, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showReport = false }) { Text("Close") } }
        )
    }

    if (ui.historyOpen) {
        SpoilageHistoryDialog(
            entries = ui.history,
            loading = ui.historyLoading,
            error = ui.historyError,
            onUndo = { vm.undoHistory(it) },
            onDismiss = { vm.closeHistory() }
        )
    }
}

private fun filterGroups(groups: List<GroupedEntry>, search: String, filter: EntryFilter): List<GroupedEntry> {
    val q = search.trim().lowercase()
    return groups.filter { g ->
        val matchesSearch = q.isBlank() || listOf(
            g.upc, g.title, g.brand, g.category, g.size, g.sourceDb, g.note, g.expirationDate
        ).any { it.lowercase().contains(q) }
        val matchesFilter = when (filter) {
            EntryFilter.ALL -> true
            EntryFilter.EXPIRING -> g.daysUntil in 0..3 && g.remaining > 0
            EntryFilter.EXPIRED -> g.daysUntil < 0 && g.remaining > 0
            EntryFilter.SHELF -> g.shelfRemaining > 0
            EntryFilter.BACKSTOCK -> g.backRemaining > 0
        }
        matchesSearch && matchesFilter
    }
}

@Composable
private fun SpoilageScanBar(
    mode: String,
    onModeChange: (String) -> Unit,
    canWrite: Boolean,
    onScan: (String) -> Unit,
    onCamera: () -> Unit
) {
    var upc by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val submit: () -> Unit = {
        val code = upc.trim()
        if (code.isNotEmpty() && canWrite) {
            focusManager.clearFocus()
            keyboard?.hide()
            onScan(code)
            upc = ""
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Mode", style = MaterialTheme.typography.labelMedium)
            if (mode == "delivery") {
                Button(onClick = { onModeChange("delivery") }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), modifier = Modifier.height(36.dp)) {
                    Text("Delivery check-in", fontSize = 12.sp)
                }
            } else {
                OutlinedButton(onClick = { onModeChange("delivery") }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), modifier = Modifier.height(36.dp)) {
                    Text("Delivery check-in", fontSize = 12.sp)
                }
            }
            if (mode == "inventory") {
                Button(onClick = { onModeChange("inventory") }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), modifier = Modifier.height(36.dp)) {
                    Text("Inventory check", fontSize = 12.sp)
                }
            } else {
                OutlinedButton(onClick = { onModeChange("inventory") }, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp), modifier = Modifier.height(36.dp)) {
                    Text("Inventory check", fontSize = 12.sp)
                }
            }
            Text(
                if (mode == "inventory") "Counts shelf/backstock lots" else "Logs incoming stock + expiration",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GroceryTextField(
                value = upc,
                onValueChange = { value -> upc = value.filter { it.isDigit() }.take(24) },
                label = "UPC / barcode",
                placeholder = if (mode == "inventory") "Scan to start inventory check" else "Scan to log expiration",
                modifier = Modifier.weight(1f),
                enabled = canWrite,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() })
            )
            OutlinedButton(onClick = submit, enabled = canWrite && upc.isNotBlank()) {
                Text("Look up")
            }
            OutlinedButton(onClick = onCamera, enabled = canWrite) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Camera")
            }
        }
        Text(
            if (!canWrite) "Read-only account — scanning and entries are disabled."
            else "Hardware HID scanner is active on this screen; tap the UPC field to type manually.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SpoilageDashboard(ui: SpoilageUiState, onViewReport: () -> Unit) {
    val maxUnits = (ui.buckets.maxOfOrNull { it.units } ?: 0).coerceAtLeast(1)
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.width(420.dp).height(150.dp)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Next 7 days", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    ui.buckets.forEach { bucket ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(
                                if (bucket.units > 0) bucket.units.toString() else "",
                                fontSize = 9.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Box(
                                modifier = Modifier
                                    .width(12.dp)
                                    .height((4 + (40 * bucket.units / maxUnits)).dp)
                                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(4.dp))
                            )
                            Text(
                                bucket.label.replace("Tomorrow", "Tmrw"),
                                fontSize = 9.sp,
                                maxLines = 1,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (ui.buckets.all { it.units == 0 }) {
                    Text("No upcoming expiry units", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (ui.redFlags.isNotEmpty()) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.width(340.dp).height(150.dp)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Red flags", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = if (ui.redFlags.isNotEmpty()) Color(0xFF991B1B) else MaterialTheme.colorScheme.onSurface)
                Text(
                    "${ui.redFlags.size} item(s) · ${ui.redFlags.sumOf { it.units }} units",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (ui.redFlags.isNotEmpty()) Color(0xFF991B1B) else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Expiring in ${ui.meta.redFlagDays.joinToString("/")} days, ≥ ${ui.meta.redFlagUnits} units",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9A3412)
                )
                ui.redFlags.take(2).forEach { flag ->
                    Text(
                        "• ${flag.title.ifBlank { flag.upc }} — ${flag.units} units",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.width(300.dp).height(150.dp)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Thrown away", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text("${ui.totalWaste} units", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "across ${ui.entries.count { it.thrownAway > 0 }} lot(s)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onViewReport, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                    Text("View 7-day report", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SpoilageListCard(
    groups: List<GroupedEntry>,
    selectedKey: String?,
    onSelect: (GroupedEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        if (groups.isEmpty()) {
            EmptyState(
                title = "No spoilage entries match",
                subtitle = "Scan a UPC in Delivery or Inventory check mode, or adjust filters.",
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(groups, key = { it.key }) { group ->
                    SpoilageRow(
                        group = group,
                        selected = selectedKey == group.key,
                        onClick = { onSelect(group) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SpoilageRow(group: GroupedEntry, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        tonalElevation = if (selected) 0.dp else 1.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    group.displayTitle,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("UPC ${group.upc}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (group.brand.isNotBlank()) {
                        Text("· ${group.brand}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (group.sourceDb.isNotBlank()) {
                        Text("· ${group.sourceDb}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ExpiryPill(group.expiry)
                    Text(
                        "Expires ${group.expirationDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (group.note.isNotBlank()) {
                    Text(
                        "Note: ${group.note}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${group.remaining} left", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(
                    "S ${group.shelfRemaining} · B ${group.backRemaining}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (group.thrownAway > 0) {
                    Text(
                        "${group.thrownAway} thrown",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun SpoilageDetailPane(
    group: GroupedEntry,
    permissions: Permissions,
    onEditLot: (EntryLot) -> Unit,
    onThrowLot: (EntryLot) -> Unit,
    onDeleteLot: (EntryLot) -> Unit,
    onAudit: () -> Unit,
    onSaveNote: (String) -> Unit
) {
    val canWrite = permissions.canWriteSpoilage
    val canDelete = permissions.canDeleteSpoilage
    var noteText by remember(group.key, group.note) { mutableStateOf(group.note) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(group.displayTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    listOf("UPC ${group.upc}", group.brand, group.category, group.size, group.sourceDb)
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ExpiryPill(group.expiry)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pill("Expires ${group.expirationDate}", Color(0xFFE2E8F0), Color(0xFF334155))
            Pill("Remaining ${group.remaining}", Color(0xFFDCFCE7), Color(0xFF166534))
            if (group.thrownAway > 0) Pill("Thrown ${group.thrownAway}", Color(0xFFFEE2E2), Color(0xFF991B1B))
        }
        if (!canWrite) {
            ToneBanner("Your permission level cannot edit spoilage entries or notes.", tone = BannerTone.INFO)
        }
        if (permissions.canAuditStock) {
            OutlinedButton(onClick = onAudit, modifier = Modifier.fillMaxWidth()) {
                Text("Audit stock (admin) — replace date lots")
            }
        }
        Text("Lots (${group.lots.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        group.lots.forEach { lot ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Pill(
                            if (lot.location == "shelf") "Shelf" else "Backstock",
                            if (lot.location == "shelf") Color(0xFFDBEAFE) else Color(0xFFFEF3C7),
                            if (lot.location == "shelf") Color(0xFF1E3A8A) else Color(0xFF92400E)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Expires ${lot.expirationDate} · lot #${lot.id}",
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Text(
                        "Qty ${lot.quantity} · Thrown ${lot.thrownAway} · Remaining ${lot.remainingQuantity} · ${lot.entryMode} · rev ${lot.rev}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(onClick = { onEditLot(lot) }, enabled = canWrite) { Text("Edit") }
                        TextButton(onClick = { onThrowLot(lot) }, enabled = canWrite) { Text("Throw away") }
                        TextButton(
                            onClick = { onDeleteLot(lot) },
                            enabled = canDelete,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) { Text("Delete") }
                    }
                }
            }
        }
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
            Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DetailRow("Quantity", "${group.quantity} total · ${group.thrownAway} thrown · ${group.remaining} remaining")
                DetailRow("Shelf", "${group.shelfRemaining} remaining (qty ${group.shelfQuantity}, thrown ${group.shelfThrown})")
                DetailRow("Backstock", "${group.backRemaining} remaining (qty ${group.backQuantity}, thrown ${group.backThrown})")
                DetailRow("Entry mode", group.lots.map { it.entryMode }.distinct().joinToString(", "))
                DetailRow("Updated", group.lots.maxOfOrNull { it.updatedAt }.orEmpty().ifBlank { "—" })
            }
        }
        ThinDivider()
        Text("Shared note", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(
            "Saved to every lot with this product + expiration date.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        GroceryTextField(
            value = noteText,
            onValueChange = { noteText = it.take(1000) },
            label = "Note",
            modifier = Modifier.fillMaxWidth(),
            enabled = canWrite,
            singleLine = false,
            maxLines = 4,
            supportingText = "${noteText.length}/1000"
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onSaveNote(noteText) },
                enabled = canWrite && noteText.trim() != group.note.trim()
            ) { Text("Save note") }
            if (noteText != group.note) {
                TextButton(onClick = { noteText = group.note }) { Text("Reset") }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            label,
            modifier = Modifier.width(140.dp),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(value, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun DeliveryEntryDialog(
    product: ReferenceProduct,
    today: String,
    onDismiss: () -> Unit,
    onSubmit: (String, Int, String, String?, (Boolean, String?) -> Unit) -> Unit
) {
    var date by remember(product.upc, today) { mutableStateOf(today) }
    var quantity by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("backstock") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    val baseDate = try { LocalDate.parse(today) } catch (_: Exception) { LocalDate.now() }

    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("Log expiration (delivery)") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    listOf(product.title.ifBlank { "(no title)" }, product.brand, product.category, product.size, product.source)
                        .filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text("UPC ${product.upc}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                GroceryTextField(
                    value = date,
                    onValueChange = { date = it.trim() },
                    label = "Expiration date (YYYY-MM-DD)",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(onClick = { date = today }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) { Text("Today", fontSize = 11.sp) }
                    OutlinedButton(onClick = { date = baseDate.plusWeeks(1).toString() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) { Text("+1 week", fontSize = 11.sp) }
                    OutlinedButton(onClick = { date = baseDate.plusMonths(1).toString() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) { Text("+1 month", fontSize = 11.sp) }
                }
                GroceryTextField(
                    value = quantity,
                    onValueChange = { value -> quantity = value.filter { it.isDigit() }.take(9) },
                    label = "Units received",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
                )
                Text("Location", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (location == "shelf") {
                        Button(onClick = { location = "shelf" }, modifier = Modifier.weight(1f)) { Text("Shelf") }
                    } else {
                        OutlinedButton(onClick = { location = "shelf" }, modifier = Modifier.weight(1f)) { Text("Shelf") }
                    }
                    if (location == "backstock") {
                        Button(onClick = { location = "backstock" }, modifier = Modifier.weight(1f)) { Text("Backstock") }
                    } else {
                        OutlinedButton(onClick = { location = "backstock" }, modifier = Modifier.weight(1f)) { Text("Backstock") }
                    }
                }
                GroceryTextField(
                    value = note,
                    onValueChange = { note = it.take(1000) },
                    label = "Note (optional, shared for this product + date)",
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = false,
                    maxLines = 3
                )
                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !submitting,
                onClick = {
                    error = ""
                    val exp = try { LocalDate.parse(date.trim()); date.trim() } catch (_: DateTimeParseException) {
                        error = "Enter the expiration date as YYYY-MM-DD."
                        return@Button
                    }
                    val qty = quantity.trim().toIntOrNull()
                    if (qty == null || qty < 1) {
                        error = "Units received must be a whole number (1 or more)."
                        return@Button
                    }
                    submitting = true
                    onSubmit(exp, qty, location, note.trim().ifEmpty { null }) { ok, msg ->
                        submitting = false
                        if (!ok) error = msg ?: "Could not log the delivery."
                    }
                }
            ) { Text(if (submitting) "Saving…" else "Save check-in") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting) { Text("Cancel") }
        }
    )
}

@Composable
private fun InventoryCheckDialog(
    product: ReferenceProduct,
    today: String,
    existingEntries: List<EntryLot>,
    onDismiss: () -> Unit,
    onSubmit: (String, List<Pair<String, Int>>, (Boolean, String?) -> Unit) -> Unit
) {
    var step by remember(product.upc) { mutableStateOf(1) }
    var location by remember(product.upc) { mutableStateOf("backstock") }
    var totalInput by remember(product.upc) { mutableStateOf("") }
    var total by remember(product.upc) { mutableStateOf<Int?>(null) }
    var lots by remember(product.upc) { mutableStateOf<List<Pair<String, Int>>>(emptyList()) }
    var dateInput by remember(product.upc) { mutableStateOf("") }
    var qtyInput by remember(product.upc) { mutableStateOf("") }
    var error by remember(product.upc) { mutableStateOf("") }
    var submitting by remember(product.upc) { mutableStateOf(false) }

    val currentLots = existingEntries.filter { it.location == location }
    val currentRemaining = currentLots.sumOf { it.remainingQuantity }
    val otherLocation = if (location == "shelf") "backstock" else "shelf"
    val otherRemaining = existingEntries.filter { it.location == otherLocation }.sumOf { it.remainingQuantity }
    val assigned = lots.sumOf { it.second }
    val totalUnits = total ?: 0

    Dialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 680.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Inventory check", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${product.title.ifBlank { "(no title)" }} · UPC ${product.upc} · ${product.source}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { if (!submitting) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
                Text(
                    when (step) {
                        1 -> "Step 1 of 4 — choose the location you counted"
                        2 -> "Step 2 of 4 — enter total units counted"
                        3 -> "Step 3 of 4 — assign lots (expiration date + units)"
                        else -> "Step 4 of 4 — confirm this is all the stock"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (step == 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (location == "shelf") {
                            Button(onClick = { location = "shelf" }, modifier = Modifier.weight(1f)) { Text("Shelf") }
                        } else {
                            OutlinedButton(onClick = { location = "shelf" }, modifier = Modifier.weight(1f)) { Text("Shelf") }
                        }
                        if (location == "backstock") {
                            Button(onClick = { location = "backstock" }, modifier = Modifier.weight(1f)) { Text("Backstock") }
                        } else {
                            OutlinedButton(onClick = { location = "backstock" }, modifier = Modifier.weight(1f)) { Text("Backstock") }
                        }
                    }
                    Text(
                        "Current $location stock: $currentRemaining unit(s) across ${currentLots.size} lot(s).",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    currentLots.forEach { lot ->
                        Text(
                            "• ${lot.expirationDate} — qty ${lot.quantity} · remaining ${lot.remainingQuantity}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDismiss) { Text("Cancel") }
                        Button(onClick = { error = ""; step = 2 }, modifier = Modifier.weight(1f)) { Text("Next: counted total") }
                    }
                } else if (step == 2) {
                    Text("Enter the total units you counted in $location (0 or more).", style = MaterialTheme.typography.bodySmall)
                    GroceryTextField(
                        value = totalInput,
                        onValueChange = { value -> totalInput = value.filter { it.isDigit() }.take(9) },
                        label = "Total units counted ($location)",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val qty = totalInput.trim().toIntOrNull()
                            if (qty == null) error = "Total units must be a whole number (0 or more)."
                            else {
                                error = ""; total = qty; lots = emptyList()
                                step = if (qty == 0) 4 else 3
                            }
                        })
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { totalInput = "0"; error = "" }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) { Text("Zero count", fontSize = 11.sp) }
                    }
                    Text("Current $location: $currentRemaining remaining across ${currentLots.size} lot(s).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { error = ""; step = 1 }) { Text("Back") }
                        TextButton(onClick = onDismiss) { Text("Cancel") }
                        Button(
                            onClick = {
                                error = ""
                                val qty = totalInput.trim().toIntOrNull()
                                if (qty == null || qty < 0) error = "Total units must be a whole number (0 or more)."
                                else {
                                    total = qty; lots = emptyList(); step = if (qty == 0) 4 else 3
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Next") }
                    }
                } else if (step == 3) {
                    Text("Total counted: $totalUnits — assign $assigned of $totalUnits units (${totalUnits - assigned} remaining).", style = MaterialTheme.typography.bodyMedium)
                    GroceryTextField(
                        value = dateInput,
                        onValueChange = { dateInput = it.trim() },
                        label = "Expiration date (YYYY-MM-DD)",
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { dateInput = today }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) { Text("Today", fontSize = 11.sp) }
                        OutlinedButton(onClick = { dateInput = safeDate(today).plusWeeks(1).toString() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) { Text("+1 week", fontSize = 11.sp) }
                        OutlinedButton(onClick = { dateInput = safeDate(today).plusMonths(1).toString() }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp), modifier = Modifier.height(32.dp)) { Text("+1 month", fontSize = 11.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        GroceryTextField(
                            value = qtyInput,
                            onValueChange = { value -> qtyInput = value.filter { it.isDigit() }.take(9) },
                            label = "Units in lot",
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                        Button(onClick = {
                            error = ""
                            val d = dateInput.trim()
                            val exp = try { LocalDate.parse(d); d } catch (_: DateTimeParseException) {
                                error = "Enter the expiration date as YYYY-MM-DD."; return@Button
                            }
                            val qty = qtyInput.trim().toIntOrNull()
                            if (qty == null || qty < 1) {
                                error = "Lot units must be a whole number (1 or more)."; return@Button
                            }
                            val remaining = totalUnits - assigned
                            if (qty > remaining) {
                                error = "Only $remaining unit(s) remain to assign."; return@Button
                            }
                            lots = lots + (exp to qty)
                            dateInput = ""; qtyInput = ""
                        }) { Text("Add lot") }
                    }
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    if (lots.isNotEmpty()) {
                        lots.forEachIndexed { index, (date, qty) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("${index + 1}. $date — $qty units", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                                TextButton(onClick = { lots = lots.toMutableList().also { it.removeAt(index) } }) { Text("Remove") }
                            }
                        }
                    } else {
                        Text("No lots added yet.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { error = ""; step = 2 }) { Text("Back") }
                        TextButton(onClick = onDismiss) { Text("Cancel") }
                        Button(
                            onClick = { error = ""; step = 4 },
                            enabled = assigned == totalUnits,
                            modifier = Modifier.weight(1f)
                        ) { Text("Review & confirm") }
                    }
                } else {
                    val newShelf = if (location == "shelf") totalUnits else otherRemaining
                    val newBack = if (location == "backstock") totalUnits else otherRemaining
                    Text("Confirm this is all the stock", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            DetailRow("Product", "${product.title.ifBlank { "(no title)" }} (${product.brand.ifBlank { "—" }})")
                            DetailRow("UPC", product.upc)
                            DetailRow("Location", location)
                            DetailRow("Counted", "$totalUnits unit(s)" + if (lots.isNotEmpty()) " across ${lots.size} lot(s)" else "")
                            DetailRow("Lots", if (lots.isEmpty()) "None — zero clears this location" else lots.joinToString("; ") { "${it.first} × ${it.second}" })
                            DetailRow("Old stock", "$currentRemaining unit(s) across ${currentLots.size} lot(s)")
                            DetailRow("Resulting stock", "Barcode Inventory: Shelf $newShelf · Backstock $newBack · Total ${newShelf + newBack} unit(s) (mirrored by server)")
                        }
                    }
                    if (totalUnits == 0) {
                        ToneBanner("Zero count will clear all active $location lots for this UPC and mirror Barcode Inventory stock.", tone = BannerTone.WARN)
                    }
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { error = ""; step = if (totalUnits == 0) 2 else 3 }, enabled = !submitting) { Text("Back") }
                        TextButton(onClick = onDismiss, enabled = !submitting) { Text("Cancel") }
                        Button(
                            onClick = {
                                submitting = true; error = ""
                                onSubmit(location, lots) { ok, msg ->
                                    submitting = false
                                    if (!ok) error = msg ?: "Could not save inventory check."
                                }
                            },
                            enabled = !submitting,
                            modifier = Modifier.weight(1f)
                        ) { Text(if (submitting) "Saving…" else "Confirm this is all the stock") }
                    }
                }
            }
        }
    }
}

private fun safeDate(iso: String): LocalDate = try {
    LocalDate.parse(iso)
} catch (_: Exception) {
    LocalDate.now()
}

@Composable
private fun EditLotDialog(
    entry: EntryLot,
    onDismiss: () -> Unit,
    onSave: (JSONObject, JSONObject) -> Unit
) {
    var date by remember(entry.id) { mutableStateOf(entry.expirationDate) }
    var quantity by remember(entry.id) { mutableStateOf(entry.quantity.toString()) }
    var location by remember(entry.id) { mutableStateOf(entry.location) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit entry #${entry.id}") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "${entry.title.ifBlank { entry.upc }} · expires ${entry.expirationDate} · ${entry.location}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                GroceryTextField(
                    value = date,
                    onValueChange = { date = it.trim() },
                    label = "Expiration date (YYYY-MM-DD)",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next)
                )
                GroceryTextField(
                    value = quantity,
                    onValueChange = { value -> quantity = value.filter { it.isDigit() }.take(9) },
                    label = "Quantity",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text("Location", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (location == "shelf") {
                        Button(onClick = { location = "shelf" }, modifier = Modifier.weight(1f)) { Text("Shelf") }
                    } else {
                        OutlinedButton(onClick = { location = "shelf" }, modifier = Modifier.weight(1f)) { Text("Shelf") }
                    }
                    if (location == "backstock") {
                        Button(onClick = { location = "backstock" }, modifier = Modifier.weight(1f)) { Text("Backstock") }
                    } else {
                        OutlinedButton(onClick = { location = "backstock" }, modifier = Modifier.weight(1f)) { Text("Backstock") }
                    }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                error = ""
                val d = date.trim()
                try {
                    LocalDate.parse(d)
                } catch (_: DateTimeParseException) {
                    error = "Enter the expiration date as YYYY-MM-DD."
                    return@Button
                }
                val qty = quantity.trim().toIntOrNull()
                if (qty == null || qty < 0) {
                    error = "Quantity must be a whole number (0 or more)."
                    return@Button
                }
                if (entry.thrownAway > qty) {
                    error = "Quantity cannot be less than thrown away (${entry.thrownAway})."
                    return@Button
                }
                val changed = JSONObject()
                val baseFields = JSONObject()
                if (d != entry.expirationDate) {
                    changed.put("expiration_date", d)
                    baseFields.put("expiration_date", entry.expirationDate)
                }
                if (qty != entry.quantity) {
                    changed.put("quantity", qty)
                    baseFields.put("quantity", entry.quantity)
                }
                if (location != entry.location) {
                    changed.put("location", location)
                    baseFields.put("location", entry.location)
                }
                if (changed.length() == 0) {
                    error = "No changes to save."
                    return@Button
                }
                onSave(changed, baseFields)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun ThrowAwayDialog(
    entry: EntryLot,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var unitsText by remember(entry.id) { mutableStateOf(entry.thrownAway.toString()) }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Throw away — entry #${entry.id}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "${entry.title.ifBlank { entry.upc }}\nExpires ${entry.expirationDate} · qty ${entry.quantity} · currently thrown ${entry.thrownAway}",
                    style = MaterialTheme.typography.bodySmall
                )
                GroceryTextField(
                    value = unitsText,
                    onValueChange = { value -> unitsText = value.filter { it.isDigit() }.take(9) },
                    label = "Units thrown away (0–${entry.quantity})",
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Text("This sets the total thrown-away count for this lot (enter 0 to clear the mark).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(onClick = {
                error = ""
                val units = unitsText.trim().toIntOrNull()
                if (units == null || units < 0) {
                    error = "Units thrown away must be a whole number (0 or more)."
                    return@Button
                }
                if (units > entry.quantity) {
                    error = "Thrown away units cannot exceed the entry's units (${entry.quantity})."
                    return@Button
                }
                onSave(units)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AuditStockDialog(
    group: GroupedEntry,
    onDismiss: () -> Unit,
    onSubmit: (Int, Int, (Boolean, String?) -> Unit) -> Unit
) {
    var shelf by remember(group.key) { mutableStateOf(group.shelfRemaining.toString()) }
    var back by remember(group.key) { mutableStateOf(group.backRemaining.toString()) }
    var error by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!submitting) onDismiss() },
        title = { Text("Audit stock (admin)") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "${group.displayTitle} · UPC ${group.upc} · expires ${group.expirationDate}",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Current: Shelf ${group.shelfRemaining} · Backstock ${group.backRemaining} · Total ${group.remaining} unit(s). This replaces this date's lots and mirrors Barcode Inventory stock.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroceryTextField(
                        value = shelf,
                        onValueChange = { value -> shelf = value.filter { it.isDigit() }.take(9) },
                        label = "Shelf",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    GroceryTextField(
                        value = back,
                        onValueChange = { value -> back = value.filter { it.isDigit() }.take(9) },
                        label = "Backstock",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                }
                val s = shelf.trim().toIntOrNull()
                val b = back.trim().toIntOrNull()
                Text(
                    if (s != null && b != null) "Barcode Inventory stock will update to match: Shelf $s · Backstock $b · Total ${s + b} unit(s)"
                    else "Enter whole-number counts for shelf and backstock.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(
                enabled = !submitting,
                onClick = {
                    error = ""
                    val s = shelf.trim().toIntOrNull()
                    val b = back.trim().toIntOrNull()
                    if (s == null || s < 0 || b == null || b < 0) {
                        error = "Shelf and backstock counts must be whole numbers (0 or more)."
                        return@Button
                    }
                    submitting = true
                    onSubmit(s, b) { ok, msg ->
                        submitting = false
                        if (!ok) error = msg ?: "Could not save the stock audit."
                    }
                }
            ) { Text(if (submitting) "Saving…" else "Save audit") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !submitting) { Text("Cancel") } }
    )
}

@Composable
private fun SpoilageHistoryDialog(
    entries: List<com.grocerysuite.core.model.HistoryEntry>,
    loading: Boolean,
    error: String?,
    onUndo: (com.grocerysuite.core.model.HistoryEntry) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Recent spoilage edits — undo") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (error != null) ToneBanner(error, tone = BannerTone.ERROR)
                if (!loading && error == null && entries.isEmpty()) {
                    Text("No recent spoilage edits for this user.", style = MaterialTheme.typography.bodySmall)
                }
                entries.forEach { entry ->
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.summary.ifBlank { "${entry.action} ${entry.target}" }, style = MaterialTheme.typography.bodySmall)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    listOf(entry.actor, entry.createdAt).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onUndo(entry) }, enabled = !loading) { Text("Undo") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

private fun propertyLabel(value: String): String = value
