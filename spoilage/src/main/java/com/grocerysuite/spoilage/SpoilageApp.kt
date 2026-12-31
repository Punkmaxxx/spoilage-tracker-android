package com.grocerysuite.spoilage

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.grocerysuite.core.model.isShortDatedDate
import com.grocerysuite.core.model.parseExpiryState
import com.grocerysuite.core.model.redFlagItems
import com.grocerysuite.core.model.shortDateDescription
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
import org.json.JSONArray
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
    var showActivity by remember { mutableStateOf(false) }
    var showRecipients by remember { mutableStateOf(false) }
    var topMenuOpen by remember { mutableStateOf(false) }
    var exportPending by remember { mutableStateOf<Pair<String, String>?>(null) }

    LaunchedEffect(session) {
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

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val pending = exportPending
        exportPending = null
        val uri = result.data?.data
        if (result.resultCode == android.app.Activity.RESULT_OK && uri != null && pending != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { out -> out.write(pending.second.toByteArray(Charsets.UTF_8)) }
                Toast.makeText(context, "Exported ${pending.first}", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(context, "Export failed: ${e.message ?: "unknown error"}", Toast.LENGTH_LONG).show()
            }
        }
    }
    val startExport: (List<EntryLot>, String, Boolean) -> Unit = { lots, fmt, selected ->
        val built = buildSpoilageExport(lots, ui.meta.today, fmt, selected)
        if (built == null) {
            Toast.makeText(
                context,
                if (selected) "Nothing to export — no entries selected." else "Nothing to export — no expiration entries match.",
                Toast.LENGTH_SHORT
            ).show()
        } else {
            exportPending = built
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType(if (fmt == "json") "application/json" else "text/csv")
                .putExtra(Intent.EXTRA_TITLE, built.first)
            exportLauncher.launch(intent)
        }
    }

    val permissions = session.permissions
    val canWrite = permissions.canWriteSpoilage
    val canDelete = permissions.canDeleteSpoilage
    val canAudit = permissions.canAuditStock
    val anyDialogOpen = showSettings || ui.conflict != null || ui.historyOpen || ui.scanProduct != null ||
        ui.unknownUpc != null || ui.trashOpen || showActivity || showRecipients ||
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
    val thrownCount = remember(groups, ui.search) { countThrownAwayGroups(groups, ui.search) }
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
                        reportText = buildReportText(ui.groups, ui.meta, ui.redFlags, ui.shortDateFlags)
                        showReport = true
                    }) { Icon(Icons.Default.List, contentDescription = "7-day report") }
                    IconButton(onClick = { vm.openTrash() }) {
                        Icon(Icons.Default.Delete, contentDescription = "Trash can")
                    }
                    IconButton(onClick = { vm.openHistory() }) {
                        Icon(Icons.Default.History, contentDescription = "Undo history")
                    }
                    IconButton(onClick = { topMenuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                    }
                    DropdownMenu(expanded = topMenuOpen, onDismissRequest = { topMenuOpen = false }) {
                        DropdownMenuItem(text = { Text("Activity log") }, onClick = { topMenuOpen = false; showActivity = true; vm.loadActivity() })
                        Divider()
                        DropdownMenuItem(text = { Text("Export CSV…") }, onClick = {
                            topMenuOpen = false
                            startExport(filtered.flatMap { it.lots }, "csv", false)
                        })
                        DropdownMenuItem(text = { Text("Export JSON…") }, onClick = {
                            topMenuOpen = false
                            startExport(filtered.flatMap { it.lots }, "json", false)
                        })
                        val selectedLots = selectedGroup?.lots.orEmpty()
                        DropdownMenuItem(text = { Text("Export selected as CSV…") }, enabled = selectedLots.isNotEmpty(), onClick = {
                            topMenuOpen = false
                            startExport(selectedLots, "csv", true)
                        })
                        DropdownMenuItem(text = { Text("Export selected as JSON…") }, enabled = selectedLots.isNotEmpty(), onClick = {
                            topMenuOpen = false
                            startExport(selectedLots, "json", true)
                        })
                        if (permissions.canSendReportEmail) {
                            Divider()
                            DropdownMenuItem(text = { Text("Send email") }, onClick = {
                                topMenuOpen = false
                                scope.launch {
                                    try {
                                        val res = vm.apiCall("POST", "api/report/send-email", JSONObject().put("days", ui.meta.reportDays))
                                        vm.showMessage("Report email sent to ${res.optInt("sent_to", 0)} recipient(s) — ${res.optString("subject")}")
                                    } catch (e: Exception) {
                                        vm.showMessage("Send email failed: ${e.message ?: "unknown error"}")
                                    }
                                }
                            })
                        }
                        if (permissions.canManageRecipients) {
                            DropdownMenuItem(text = { Text("Email recipients…") }, onClick = { topMenuOpen = false; showRecipients = true })
                        }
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
                                reportText = buildReportText(ui.groups, ui.meta, ui.redFlags, ui.shortDateFlags)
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
                                    label = {
                                        Text(
                                            if (filter == EntryFilter.THROWN) "Thrown away ($thrownCount)" else filter.label,
                                            fontSize = 12.sp
                                        )
                                    }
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

    ui.unknownUpc?.let { code ->
        val canCreate = permissions.canCreateProducts
        AlertDialog(
            onDismissRequest = { vm.clearUnknownProduct() },
            title = { Text("Product not in the database") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This product isn't in the database, please add this item with the Barcode Inventory App. Make sure you're in the right aisle/database when adding new items.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (code.isNotBlank()) {
                        Text("UPC/EAN  $code", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    }
                    if (!canCreate) {
                        Text(
                            "Your account does not have permission to create new products — ask an admin.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = canCreate,
                    onClick = {
                        openInventoryForUpc(context, core.baseUrl(), code)
                        vm.clearUnknownProduct()
                    }
                ) { Text("Open Barcode Inventory") }
            },
            dismissButton = {
                TextButton(onClick = { vm.clearUnknownProduct() }) { Text("Cancel") }
            }
        )
    }

    if (ui.trashOpen) {
        TrashDialog(
            entries = ui.trashEntries,
            loading = ui.trashLoading,
            busy = ui.trashBusy,
            error = ui.trashError,
            selected = ui.trashSelected,
            onToggle = { vm.toggleTrashSelected(it) },
            onRestore = { vm.restoreTrash() },
            onClose = { vm.closeTrash() }
        )
    }

    if (showActivity) {
        ActivityLogDialog(
            entries = ui.activityEntries,
            loading = ui.activityLoading,
            error = ui.activityError,
            onRefresh = { vm.loadActivity() },
            onDismiss = { showActivity = false }
        )
    }

    if (showRecipients) {
        ReportRecipientsDialog(
            vm = vm,
            onDismiss = { showRecipients = false },
            onNotice = { msg -> vm.showMessage(msg) }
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
                onSubmit = { date, shelf, backstock, note, onDone ->
                    vm.createEntry(product, date, shelf, backstock, note, onDone)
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

private fun groupMatchesSearch(g: GroupedEntry, q: String): Boolean {
    if (q.isBlank()) return true
    return listOf(
        g.upc, g.title, g.brand, g.category, g.size, g.sourceDb, g.note, g.expirationDate
    ).any { it.lowercase().contains(q) }
}

private fun countThrownAwayGroups(groups: List<GroupedEntry>, search: String): Int {
    val q = search.trim().lowercase()
    return groups.count { it.fullyThrownAway && groupMatchesSearch(it, q) }
}

private fun filterGroups(groups: List<GroupedEntry>, search: String, filter: EntryFilter): List<GroupedEntry> {
    val q = search.trim().lowercase()
    return groups.filter { g ->
        if (!groupMatchesSearch(g, q)) return@filter false
        // Fully thrown-away groups stay hidden behind the Thrown away filter.
        if (filter == EntryFilter.THROWN) return@filter g.fullyThrownAway
        if (g.fullyThrownAway) return@filter false
        when (filter) {
            EntryFilter.ALL, EntryFilter.THROWN -> true
            EntryFilter.EXPIRING -> g.daysUntil <= 2 && g.remaining > 0
            EntryFilter.EXPIRED -> g.daysUntil < 0 && g.remaining > 0
            EntryFilter.SHELF -> g.shelfRemaining > 0 && g.backRemaining == 0
            EntryFilter.BACKSTOCK -> g.backRemaining > 0 && g.shelfRemaining == 0
        }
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
            color = if (ui.shortDateFlags.isNotEmpty()) Color(0xFFFEE2E2) else MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.width(320.dp).height(150.dp)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Short-dated deliveries",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (ui.shortDateFlags.isNotEmpty()) Color(0xFF991B1B) else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${ui.shortDateFlags.size} item(s) · ${ui.shortDateFlags.sumOf { it.units }} units",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (ui.shortDateFlags.isNotEmpty()) Color(0xFF991B1B) else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "Contact vendor for credit · short-dated at check-in",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF9A3412)
                )
                ui.shortDateFlags.take(1).forEach { f ->
                    Text(
                        "• ${f.title.ifBlank { f.upc }} — ${f.units} units",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(onClick = onViewReport, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                    Text("View report", fontSize = 12.sp)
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
                    if (group.lots.any { it.shortDated }) {
                        Pill("Short-dated", Color(0xFFFEE2E2), Color(0xFF991B1B))
                    }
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
            if (group.lots.any { it.shortDated }) Pill("Short-dated", Color(0xFFFEE2E2), Color(0xFF991B1B))
        }
        if (!canWrite) {
            ToneBanner("Your permission level cannot edit spoilage entries or notes.", tone = BannerTone.INFO)
        }
        if (permissions.canAuditStock && permissions.canResetStock) {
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
private fun ShortDateWarningDialog(
    onCancel: () -> Unit,
    onContinue: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("SHORT-DATED DELIVERY WARNING") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "YOU MAY HAVE BEEN SHORT-DATED BY THE VENDOR. PLEASE CONTACT YOUR MANAGER AND APPROPRIATE VENDOR, TO REPORT THIS INCIDENT AND RECIEVE CREDIT.",
                    color = Color(0xFF991B1B),
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "YOU CAN STILL CHECK IN THIS INVENTORY. AN URGENT TASK WILL BE CREATED FOR ADMIN USERS TO CONTACT THE VENDOR FOR CREDIT.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onContinue,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C))
            ) { Text("Continue check-in") }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } }
    )
}

@Composable
private fun DeliveryEntryDialog(
    product: ReferenceProduct,
    today: String,
    onDismiss: () -> Unit,
    onSubmit: (String, Int, Int, String?, (Boolean, String?) -> Unit) -> Unit
) {
    var date by remember(product.upc, today) { mutableStateOf(today) }
    var shelfText by remember { mutableStateOf("") }
    var backText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var submitting by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<Triple<String, Int, Int>?>(null) }
    var showShortWarning by remember { mutableStateOf(false) }
    val baseDate = try { LocalDate.parse(today) } catch (_: Exception) { LocalDate.now() }

    fun parseQty(raw: String, label: String): Int? {
        val t = raw.trim()
        if (t.isEmpty()) return 0
        if (!Regex("^\\d+$").matches(t)) {
            error = "$label must be a whole number (0 or more)."
            return null
        }
        val n = t.toIntOrNull()
        if (n == null || n > 10_000_000) {
            error = "$label is too large."
            return null
        }
        return n
    }

    fun performSave(exp: String, shelf: Int, back: Int) {
        if (submitting) return
        submitting = true
        onSubmit(exp, shelf, back, note.trim().ifEmpty { null }) { ok, msg ->
            submitting = false
            if (!ok) error = msg ?: "Could not log the delivery."
        }
    }

    AlertDialog(
        onDismissRequest = { if (!submitting && !showShortWarning) onDismiss() },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroceryTextField(
                        value = shelfText,
                        onValueChange = { value -> shelfText = value.filter { it.isDigit() }.take(9) },
                        label = "Shelf stock",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
                    )
                    GroceryTextField(
                        value = backText,
                        onValueChange = { value -> backText = value.filter { it.isDigit() }.take(9) },
                        label = "Backstock",
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)
                    )
                }
                Text("Enter shelf and backstock units received together (blank = 0; at least one must be more than 0).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    val s = parseQty(shelfText, "Shelf stock") ?: return@Button
                    val b = parseQty(backText, "Backstock") ?: return@Button
                    if (s + b <= 0) {
                        error = "Enter shelf stock or backstock units (at least one must be more than 0)."
                        return@Button
                    }
                    if (isShortDatedDate(exp, today)) {
                        pending = Triple(exp, s, b)
                        showShortWarning = true
                    } else {
                        performSave(exp, s, b)
                    }
                }
            ) { Text(if (submitting) "Saving…" else "Save check-in") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !submitting && !showShortWarning) { Text("Cancel") }
        }
    )

    if (showShortWarning) {
        ShortDateWarningDialog(
            onCancel = { showShortWarning = false },
            onContinue = {
                showShortWarning = false
                pending?.let { (exp, s, b) -> performSave(exp, s, b) }
            }
        )
    }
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

@Composable
private fun ActivityLogDialog(
    entries: List<ActivityItem>,
    loading: Boolean,
    error: String?,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Activity log") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (error != null) ToneBanner(error, tone = BannerTone.ERROR)
                if (!loading && error == null && entries.isEmpty()) {
                    Text("No activity recorded yet.", style = MaterialTheme.typography.bodySmall)
                }
                entries.forEach { e ->
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)) {
                        Column(Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${e.at.take(16)} · ${e.actor.ifBlank { "unknown" }} (${e.actorRole}) · ${e.action}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                listOf(e.dbSlug, e.target, e.device, e.detail).filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        dismissButton = { TextButton(onClick = onRefresh, enabled = !loading) { Text("↻ Refresh") } }
    )
}

@Composable
private fun ReportRecipientsDialog(
    vm: SpoilageViewModel,
    onDismiss: () -> Unit,
    onNotice: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(true) }
    var emails by remember { mutableStateOf("") }
    var sendTime by remember { mutableStateOf("07:00") }
    var frequency by remember { mutableStateOf("daily") }
    var sourceText by remember { mutableStateOf("") }
    var scheduleText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    fun scheduleLabel(sch: JSONObject?): String {
        val time = sch?.optString("send_time", "07:00")?.take(5)?.ifBlank { "07:00" } ?: "07:00"
        val freq = when (sch?.optString("frequency")) {
            "twice_daily" -> "2x a day"
            "daily" -> "1x a day"
            "every_3_days" -> "1x 3 days"
            "weekly" -> "1x week"
            else -> sch?.optString("frequency")?.ifBlank { "1x a day" } ?: "1x a day"
        }
        val tz = sch?.optString("timezone")?.ifBlank { "store time" } ?: "store time"
        var text = "$freq at $time ($tz)"
        val last = sch?.optString("last_sent_date")?.takeUnless { it.isNullOrBlank() }
            ?: sch?.optString("last_sent_at")?.take(10)?.takeUnless { it.isNullOrBlank() }
        text += if (!last.isNullOrBlank()) " · last sent $last" else " · not sent yet"
        return text
    }

    fun stringArray(o: JSONObject?, key: String): List<String> {
        val arr = o?.optJSONArray(key) ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            if (arr.isNull(i)) null else arr.optString(i, "").takeIf { it.isNotBlank() }
        }
    }

    LaunchedEffect(Unit) {
        try {
            val data = vm.apiCall("GET", "api/report/recipients")
            val stored = stringArray(data, "recipients")
            val fallback = stringArray(data, "fallback")
            val effective = stringArray(data, "effective").ifEmpty { fallback }
            emails = (if (stored.isNotEmpty()) stored else effective).joinToString("\n")
            val sch = data.optJSONObject("schedule")
            sendTime = sch?.optString("send_time", "07:00")?.take(5)?.ifBlank { "07:00" } ?: "07:00"
            frequency = sch?.optString("frequency")?.ifBlank { "daily" } ?: "daily"
            sourceText = if (data.optString("source") == "list" || stored.isNotEmpty()) {
                "Using the saved admin list below. Saving replaces the list; leave empty to fall back to the configured default."
            } else {
                "No saved admin list yet — showing configured fallback (${fallback.joinToString(", ")}). Saving these addresses creates the admin list."
            }
            scheduleText = "Schedule: " + scheduleLabel(sch)
        } catch (e: Exception) {
            error = e.message ?: "Could not load recipients."
        } finally {
            loading = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Email recipients") },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(sourceText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                GroceryTextField(
                    value = emails,
                    onValueChange = { emails = it },
                    label = "Recipient emails (one per line or comma separated)",
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !saving && !loading,
                    singleLine = false,
                    maxLines = 5
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroceryTextField(
                        value = sendTime,
                        onValueChange = { sendTime = it.take(5) },
                        label = "Send time (HH:MM)",
                        modifier = Modifier.width(150.dp),
                        enabled = !saving && !loading
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Frequency", style = MaterialTheme.typography.labelSmall)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("twice_daily" to "2x a day", "daily" to "1x a day", "every_3_days" to "1x 3 days", "weekly" to "1x week").forEach { (key, label) ->
                                FilterChip(
                                    selected = frequency == key,
                                    onClick = { frequency = key },
                                    label = { Text(label, fontSize = 10.sp) },
                                    enabled = !saving && !loading
                                )
                            }
                        }
                    }
                }
                Text(scheduleText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            Button(enabled = !saving && !loading, onClick = {
                error = ""
                val m = Regex("^(\\d{1,2}):(\\d{2})$").matchEntire(sendTime.trim())
                if (m == null) {
                    error = "Choose a send time (HH:MM)."
                    return@Button
                }
                val hh = m.groupValues[1].toInt()
                val mm = m.groupValues[2].toInt()
                if (hh > 23 || mm > 59) {
                    error = "Choose a send time (HH:MM)."
                    return@Button
                }
                val tokens = emails.split(Regex("[,;\\n]+")).map { it.trim() }.filter { it.isNotEmpty() }
                val arr = JSONArray()
                tokens.forEach { arr.put(it) }
                val body = JSONObject()
                    .put("emails", arr)
                    .put("send_time", "${hh.toString().padStart(2, '0')}:${mm.toString().padStart(2, '0')}")
                    .put("frequency", frequency)
                saving = true
                scope.launch {
                    try {
                        val res = vm.apiCall("POST", "api/report/recipients", body)
                        val saved = stringArray(res, "recipients")
                        val msg = "Report recipients saved: ${saved.size} address(es)" +
                            (if (saved.isNotEmpty()) " — ${saved.joinToString(", ")}" else " (using configured fallback)") +
                            " · " + scheduleLabel(res.optJSONObject("schedule"))
                        onNotice(msg)
                        onDismiss()
                    } catch (e: Exception) {
                        error = e.message ?: "Could not save recipients."
                        saving = false
                    }
                }
            }) { Text(if (saving) "Saving…" else "Save recipients") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("Cancel") } }
    )
}

private fun openInventoryForUpc(context: Context, baseUrl: String, upc: String) {
    val code = upc.trim()
    if (code.isEmpty()) return
    val pkg = "com.grocerysuite.inventory"
    try {
        // Package must be declared in <queries> for Android 11+ visibility.
        context.packageManager.getPackageInfo(pkg, 0)
        val intent = Intent()
            .setClassName(pkg, "com.grocerysuite.inventory.MainActivity")
            .putExtra("add_upc", code)
        context.startActivity(intent)
        return
    } catch (_: Exception) {
        // Fall back to the web inventory quick-add deep link when the app is absent.
    }
    try {
        val url = baseUrl.trim().trimEnd('/') + "/inventory/?add=" + Uri.encode(code)
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        // Nothing else to do; the dialog already told the user where to add it.
    }
}

@Composable
private fun TrashDialog(
    entries: List<EntryLot>,
    loading: Boolean,
    busy: Boolean,
    error: String?,
    selected: Set<Long>,
    onToggle: (Long) -> Unit,
    onRestore: () -> Unit,
    onClose: () -> Unit
) {
    val count = selected.size
    Dialog(
        onDismissRequest = { if (!busy) onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).heightIn(max = 680.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Trash can", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose, enabled = !busy) { Text("Close") }
                }
                Text(
                    "Deleted entries stay here for 14 days, then are automatically deleted permanently. Select an entry to restore it to the inventory.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (loading) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (error != null) ToneBanner(error, tone = BannerTone.ERROR)
                if (!loading && error == null && entries.isEmpty()) {
                    Text(
                        "Trash is empty. Deleted entries stay here for 14 days before they are permanently removed.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        val checked = entry.id in selected
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth().clickable(enabled = !busy) { onToggle(entry.id) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { onToggle(entry.id) }, enabled = !busy)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(entry.title.ifBlank { entry.upc }, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "UPC ${entry.upc} · expires ${entry.expirationDate} · ${entry.location} · qty ${entry.quantity} · ${entry.entryMode}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "Deleted ${entry.deletedAt.take(16)} · ${entry.daysLeft} day(s) left",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = onClose, enabled = !busy) { Text("Close") }
                    Spacer(Modifier.weight(1f))
                    Button(enabled = count > 0 && !busy && !loading, onClick = onRestore) {
                        Text(
                            when {
                                busy -> "Restoring…"
                                count > 1 -> "Restore selected entries ($count)"
                                else -> "Restore selected entry"
                            }
                        )
                    }
                }
            }
        }
    }
}

private fun propertyLabel(value: String): String = value
