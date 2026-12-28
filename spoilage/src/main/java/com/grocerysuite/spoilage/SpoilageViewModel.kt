package com.grocerysuite.spoilage

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.grocerysuite.core.GroceryCore
import com.grocerysuite.core.api.ApiException
import com.grocerysuite.core.api.NetworkException
import com.grocerysuite.core.model.ConflictInfo
import com.grocerysuite.core.model.DayBucket
import com.grocerysuite.core.model.EntryLot
import com.grocerysuite.core.model.EntryResult
import com.grocerysuite.core.model.GroupedEntry
import com.grocerysuite.core.model.HistoryEntry
import com.grocerysuite.core.model.MetaInfo
import com.grocerysuite.core.model.RedFlagItem
import com.grocerysuite.core.model.ReferenceProduct
import com.grocerysuite.core.model.SessionInfo
import com.grocerysuite.core.model.auditStockBody
import com.grocerysuite.core.model.createEntryBody
import com.grocerysuite.core.model.dayBuckets
import com.grocerysuite.core.model.deleteEntryBody
import com.grocerysuite.core.model.groupEntries
import com.grocerysuite.core.model.int
import com.grocerysuite.core.model.inventoryCheckBody
import com.grocerysuite.core.model.newOpId
import com.grocerysuite.core.model.parseCheckResult
import com.grocerysuite.core.model.parseEntries
import com.grocerysuite.core.model.parseEntry
import com.grocerysuite.core.model.parseEntryResult
import com.grocerysuite.core.model.parseMeta
import com.grocerysuite.core.model.parseReferenceProduct
import com.grocerysuite.core.model.patchEntryBody
import com.grocerysuite.core.model.redFlagItems
import com.grocerysuite.core.model.setNoteBody
import com.grocerysuite.core.model.str
import com.grocerysuite.core.model.undoBody
import com.grocerysuite.core.outbox.OutboxFlushResult
import com.grocerysuite.core.outbox.SyncEvents
import com.grocerysuite.core.scanner.BarcodeNormalizer
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate

enum class EntryFilter(val label: String) {
    ALL("All"),
    EXPIRING("Expiring ≤3d"),
    EXPIRED("Expired"),
    SHELF("Shelf only"),
    BACKSTOCK("Backstock only")
}

data class SpoilageUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val entries: List<EntryLot> = emptyList(),
    val groups: List<GroupedEntry> = emptyList(),
    val meta: MetaInfo = MetaInfo(today = LocalDate.now().toString(), tz = "America/New_York"),
    val redFlags: List<RedFlagItem> = emptyList(),
    val buckets: List<DayBucket> = emptyList(),
    val search: String = "",
    val filter: EntryFilter = EntryFilter.ALL,
    val selectedKey: String? = null,
    val offline: Boolean = false,
    val pendingCount: Int = 0,
    val error: String? = null,
    val message: String? = null,
    val conflict: ConflictInfo? = null,
    val historyOpen: Boolean = false,
    val historyLoading: Boolean = false,
    val history: List<HistoryEntry> = emptyList(),
    val historyError: String? = null,
    val scanProduct: ReferenceProduct? = null,
    val busy: Boolean = false,
    val expiryAlertsEnabled: Boolean = false
) {
    val totalRemaining: Int get() = groups.sumOf { it.remaining }
    val totalWaste: Int get() = entries.sumOf { it.thrownAway }
}

class SpoilageViewModel(app: Application) : AndroidViewModel(app) {
    private val core = GroceryCore.get(app)
    private val _ui = MutableStateFlow(SpoilageUiState(expiryAlertsEnabled = core.expiryAlertsEnabled()))
    val ui = _ui.asStateFlow()

    private var session: SessionInfo? = null
    private var boundUsername: String? = null
    private var loadJob: Job? = null
    private var conflictForce: (() -> Unit)? = null

    init {
        viewModelScope.launch {
            core.network.online.collect { online ->
                _ui.update { it.copy(offline = !online) }
            }
        }
        viewModelScope.launch {
            core.db.outboxDao().observeCount().collect { count ->
                _ui.update { it.copy(pendingCount = count) }
            }
        }
        viewModelScope.launch {
            SyncEvents.flushed.collect { result ->
                if (result.synced > 0 || result.dropped > 0) {
                    _ui.update { it.copy(message = flushMessage(result)) }
                    loadData(showLoading = false)
                }
            }
        }
    }

    private val permissions get() = session?.permissions
    private val canWrite get() = permissions?.canWriteSpoilage == true
    private val canDelete get() = permissions?.canDeleteSpoilage == true
    private val canAudit get() = permissions?.canAuditStock == true

    fun bind(info: SessionInfo) {
        session = info
        val username = info.user?.username ?: ""
        if (boundUsername == username) return
        boundUsername = username
        _ui.value = SpoilageUiState(
            loading = true,
            offline = !core.network.isOnline(),
            pendingCount = _ui.value.pendingCount,
            expiryAlertsEnabled = core.expiryAlertsEnabled()
        )
        loadData(showLoading = true)
    }

    fun loadData(showLoading: Boolean = false) {
        loadJob?.cancel()
        _ui.update {
            it.copy(
                loading = showLoading,
                refreshing = !showLoading,
                error = null
            )
        }
        loadJob = viewModelScope.launch {
            try {
                if (!core.network.isOnline()) throw NetworkException("Offline")
                val meta = core.api.getMeta()
                val entries = core.api.getEntries()
                core.cachePutJson(CACHE_META, meta.raw)
                core.cachePutJson(CACHE_ENTRIES, entries.raw)
                applyData(meta.data, entries.data, offline = false)
            } catch (e: Exception) {
                val cachedEntries = core.cacheGetJson(CACHE_ENTRIES)
                val cachedMeta = core.cacheGetJson(CACHE_META)
                val canUseCache = cachedEntries != null &&
                    (e is NetworkException || (e is ApiException && e.status >= 500))
                if (canUseCache) {
                    val meta = cachedMeta?.let { parseMeta(it) }
                        ?: MetaInfo(today = LocalDate.now().toString(), tz = "America/New_York")
                    applyData(meta, parseEntries(cachedEntries!!), offline = !core.network.isOnline())
                } else {
                    _ui.update {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = friendly(e)
                        )
                    }
                }
            }
        }
    }

    private fun applyData(meta: MetaInfo, entries: List<EntryLot>, offline: Boolean) {
        val groups = groupEntries(entries, meta.today)
        val flags = redFlagItems(groups, meta)
        val buckets = dayBuckets(groups, meta)
        _ui.update { st ->
            st.copy(
                loading = false,
                refreshing = false,
                entries = entries,
                groups = groups,
                meta = meta,
                redFlags = flags,
                buckets = buckets,
                selectedKey = st.selectedKey?.takeIf { key -> groups.any { it.key == key } },
                offline = offline,
                error = null
            )
        }
    }

    fun selectGroup(key: String?) {
        _ui.update { it.copy(selectedKey = key) }
    }

    fun selectedGroup(): GroupedEntry? {
        val st = _ui.value
        val key = st.selectedKey ?: return null
        return st.groups.firstOrNull { it.key == key }
    }

    fun setSearch(value: String) {
        _ui.update { it.copy(search = value) }
    }

    fun setFilter(filter: EntryFilter) {
        _ui.update { it.copy(filter = filter) }
    }

    fun refresh() {
        loadData(showLoading = false)
    }

    fun syncNow() {
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            val result = core.flushOutbox()
            _ui.update {
                it.copy(
                    busy = false,
                    message = if (result.synced > 0 || result.dropped > 0) flushMessage(result)
                    else if (result.stopped) "Sync stopped: ${result.error ?: "will retry when online"}"
                    else "Nothing to sync"
                )
            }
            if (result.synced > 0 || result.dropped > 0) loadData(showLoading = false)
        }
    }

    fun clearMessage() {
        _ui.update { it.copy(message = null) }
    }

    fun clearScanProduct() {
        _ui.update { it.copy(scanProduct = null) }
    }

    fun setExpiryAlertsEnabled(enabled: Boolean) {
        core.setExpiryAlertsEnabled(enabled)
        _ui.update { it.copy(expiryAlertsEnabled = enabled) }
    }

    // --------------------------------------------------------------------- scan

    fun handleScan(raw: String) {
        val value = raw.trim()
        val code = BarcodeNormalizer.normalizeHid(value, minLen = 4) ?: run {
            _ui.update { it.copy(message = "Ignored non-numeric barcode: $value") }
            return
        }
        if (!canWrite) {
            _ui.update { it.copy(message = "Read-only accounts cannot add spoilage entries.") }
            return
        }
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                if (!core.network.isOnline()) throw NetworkException("Offline")
                val fetched = core.api.getReferenceProduct(code)
                core.cachePutJson("ref_product:$code", fetched.raw)
                _ui.update {
                    it.copy(
                        scanProduct = fetched.data,
                        message = "${fetched.data.upc}  ${fetched.data.title.ifBlank { "(no title)" }}  [${fetched.data.source}]"
                    )
                }
            } catch (e: NetworkException) {
                val cached = core.cacheGetJson("ref_product:$code")?.let { parseReferenceProduct(it) }
                    ?: _ui.value.entries.firstOrNull { it.upc == code }?.let {
                        ReferenceProduct(
                            upc = it.upc,
                            title = it.title,
                            brand = it.brand,
                            category = it.category,
                            size = it.size,
                            source = it.source.ifBlank { it.sourceDb }
                        )
                    }
                if (cached != null) {
                    _ui.update { it.copy(scanProduct = cached, message = "Offline — using cached product info.") }
                } else {
                    _ui.update { it.copy(message = "Offline — cannot look up $code; connect to add a new product.") }
                }
            } catch (e: ApiException) {
                if (e.status == 404) {
                    _ui.update {
                        it.copy(message = "$code is not in the reference catalog — add it in Barcode Inventory first.")
                    }
                } else {
                    _ui.update { it.copy(message = e.message) }
                }
            } catch (e: Exception) {
                _ui.update { it.copy(message = friendly(e)) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    // -------------------------------------------------------------- delivery entry

    fun createEntry(
        upc: String,
        expirationDate: String,
        quantity: Int,
        location: String,
        thrownAway: Int? = null,
        note: String? = null,
        onDone: (Boolean, String?) -> Unit
    ) {
        if (!canWrite) {
            onDone(false, "Read-only accounts cannot add spoilage entries.")
            return
        }
        val opId = newOpId()
        val body = createEntryBody(upc, expirationDate, quantity, location, thrownAway, note, opId)
        val path = "api/expirations"
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                if (!core.network.isOnline()) throw NetworkException("Offline")
                val raw = core.api.execute("POST", path, body)
                val result = parseEntryResult(raw)
                val inv = inventoryMessage(result.inventory)
                _ui.update {
                    it.copy(
                        scanProduct = null,
                        message = "Logged $upc — expires $expirationDate · qty $quantity · $location$inv"
                    )
                }
                loadData(showLoading = false)
                onDone(true, null)
            } catch (e: NetworkException) {
                core.outbox.enqueueWithId("POST", path, body, opId)
                _ui.update {
                    it.copy(
                        scanProduct = null,
                        message = "Offline — delivery check-in queued for sync."
                    )
                }
                onDone(true, null)
            } catch (e: ApiException) {
                _ui.update { it.copy(message = e.message) }
                onDone(false, e.message)
            } catch (e: Exception) {
                val msg = friendly(e)
                _ui.update { it.copy(message = msg) }
                onDone(false, msg)
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    fun submitInventoryCheck(
        upc: String,
        location: String,
        lots: List<Pair<String, Int>>,
        onDone: (Boolean, String?) -> Unit
    ) {
        if (!canWrite) {
            onDone(false, "Read-only accounts cannot amend spoilage stock.")
            return
        }
        if (!core.network.isOnline()) {
            val msg = "Inventory check needs a connection — nothing changed. Reconnect and try again."
            _ui.update { it.copy(message = msg) }
            onDone(false, msg)
            return
        }
        val opId = newOpId()
        val body = inventoryCheckBody(upc, location, lots, opId)
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                val raw = core.api.execute("POST", "api/expirations/check", body)
                val result = parseCheckResult(raw)
                val inv = inventoryMessage(result.inventory)
                val title = ui.value.scanProduct?.title?.ifBlank { upc } ?: upc
                _ui.update {
                    it.copy(
                        scanProduct = null,
                        message = "Inventory check saved: $title — $location ${result.units} unit(s) across ${result.lots} lot(s).$inv"
                    )
                }
                loadData(showLoading = false)
                onDone(true, null)
            } catch (e: ApiException) {
                _ui.update { it.copy(message = e.message) }
                onDone(false, e.message)
            } catch (e: Exception) {
                val msg = friendly(e)
                _ui.update { it.copy(message = msg) }
                onDone(false, msg)
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    // ---------------------------------------------------------------- patch entry

    fun patchEntry(entry: EntryLot, changed: JSONObject, baseFields: JSONObject) {
        if (!canWrite) {
            _ui.update { it.copy(message = "Your permission level cannot edit spoilage entries.") }
            return
        }
        val opId = newOpId()
        val body = patchEntryBody(changed, baseFields, entry.rev, false, opId)
        val path = "api/expirations/${entry.id}"
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                if (!core.network.isOnline()) throw NetworkException("Offline")
                val raw = core.api.execute("PATCH", path, body)
                applyEntryResult(raw, "Updated entry #${entry.id}")
                loadData(showLoading = false)
            } catch (e: NetworkException) {
                core.outbox.enqueueWithId("PATCH", path, body, opId)
                applyEntryLocal(applyEntryChanges(entry, changed))
                _ui.update { it.copy(message = "Offline — entry edit queued for sync.") }
            } catch (e: ApiException) {
                if (e.isConflict) {
                    val info = e.conflict ?: ConflictInfo(e.message)
                    conflictForce = { forcePatchEntry(entry, changed, baseFields, info) }
                    _ui.update { it.copy(conflict = info) }
                } else {
                    _ui.update { it.copy(message = e.message) }
                }
            } catch (e: Exception) {
                _ui.update { it.copy(message = friendly(e)) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    private fun forcePatchEntry(entry: EntryLot, changed: JSONObject, baseFields: JSONObject, info: ConflictInfo) {
        val currentRev = info.currentRev ?: info.entry?.rev ?: entry.rev
        val opId = newOpId()
        val body = patchEntryBody(changed, baseFields, currentRev, force = true, opId = opId)
        val path = "api/expirations/${entry.id}"
        _ui.update { it.copy(conflict = null, busy = true) }
        conflictForce = null
        viewModelScope.launch {
            try {
                if (!core.network.isOnline()) {
                    core.outbox.enqueueWithId("PATCH", path, body, opId)
                    applyEntryLocal(applyEntryChanges(entry, changed))
                    _ui.update { it.copy(message = "Offline — queued forced entry edit.") }
                } else {
                    val raw = core.api.execute("PATCH", path, body)
                    applyEntryResult(raw, "Updated entry #${entry.id} (forced)")
                    loadData(showLoading = false)
                }
            } catch (e: Exception) {
                _ui.update { it.copy(message = friendly(e)) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    private fun applyEntryResult(raw: JSONObject, prefix: String) {
        val result = parseEntryResult(raw)
        val entry = result.entry
        if (entry != null) applyEntryLocal(entry)
        var msg = "$prefix — expires ${entry?.expirationDate ?: ""} · ${entry?.location ?: ""} · qty ${entry?.quantity ?: ""}"
        if (result.notices.isNotEmpty()) msg += " · also changed elsewhere: ${result.notices.joinToString(", ")}"
        val inv = inventoryMessage(result.inventory)
        _ui.update { it.copy(message = msg + inv) }
    }

    private fun applyEntryLocal(entry: EntryLot) {
        val st = _ui.value
        val entries = st.entries.toMutableList()
        val idx = entries.indexOfFirst { it.id == entry.id }
        if (idx >= 0) entries[idx] = entry else entries.add(entry)
        applyData(st.meta, entries, offline = st.offline)
    }

    private fun applyEntryChanges(entry: EntryLot, changed: JSONObject): EntryLot {
        var out = entry
        if (changed.has("expiration_date")) out = out.copy(expirationDate = changed.str("expiration_date"))
        if (changed.has("quantity")) out = out.copy(quantity = changed.int("quantity"))
        if (changed.has("location")) out = out.copy(location = changed.str("location").let { if (it == "shelf") "shelf" else "backstock" })
        if (changed.has("thrown_away")) out = out.copy(thrownAway = changed.int("thrown_away"))
        if (changed.has("note")) out = out.copy(note = changed.str("note"))
        out = out.copy(remainingQuantity = maxOf(0, out.quantity - out.thrownAway))
        return out
    }

    fun keepConflict() {
        val conflict = _ui.value.conflict
        conflictForce = null
        if (conflict == null) {
            _ui.update { it.copy(conflict = null) }
            return
        }
        val entry = conflict.entry
        if (entry != null) applyEntryLocal(entry)
        _ui.update { it.copy(conflict = null, message = "Kept the server version.") }
    }

    fun forceConflict() {
        val action = conflictForce
        if (action != null) action() else _ui.update { it.copy(conflict = null) }
    }

    // ----------------------------------------------------------- delete / note / audit

    fun deleteEntry(entry: EntryLot) {
        if (!canDelete) {
            _ui.update { it.copy(message = "Admin permission is required to delete expiration entries.") }
            return
        }
        val opId = newOpId()
        val body = deleteEntryBody(entry.rev, false, opId)
        val path = "api/expirations/${entry.id}"
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                if (!core.network.isOnline()) throw NetworkException("Offline")
                core.api.execute("DELETE", path, body)
                removeLocalEntry(entry.id)
                _ui.update { it.copy(message = "Deleted entry #${entry.id}: ${entry.title.ifBlank { entry.upc }} — expires ${entry.expirationDate}") }
                loadData(showLoading = false)
            } catch (e: NetworkException) {
                core.outbox.enqueueWithId("DELETE", path, body, opId)
                removeLocalEntry(entry.id)
                _ui.update { it.copy(message = "Offline — deletion queued for sync.") }
            } catch (e: ApiException) {
                if (e.isConflict) {
                    val info = e.conflict ?: ConflictInfo(e.message)
                    conflictForce = { forceDeleteEntry(entry, info) }
                    _ui.update { it.copy(conflict = info) }
                } else {
                    _ui.update { it.copy(message = e.message) }
                }
            } catch (e: Exception) {
                _ui.update { it.copy(message = friendly(e)) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    private fun forceDeleteEntry(entry: EntryLot, info: ConflictInfo) {
        val currentRev = info.currentRev ?: info.entry?.rev ?: entry.rev
        val opId = newOpId()
        val body = deleteEntryBody(currentRev, force = true, opId = opId)
        val path = "api/expirations/${entry.id}"
        _ui.update { it.copy(conflict = null, busy = true) }
        conflictForce = null
        viewModelScope.launch {
            try {
                if (!core.network.isOnline()) {
                    core.outbox.enqueueWithId("DELETE", path, body, opId)
                    removeLocalEntry(entry.id)
                    _ui.update { it.copy(message = "Offline — queued forced deletion.") }
                } else {
                    core.api.execute("DELETE", path, body)
                    removeLocalEntry(entry.id)
                    _ui.update { it.copy(message = "Forced delete entry #${entry.id} (${entry.upc})") }
                    loadData(showLoading = false)
                }
            } catch (e: Exception) {
                _ui.update { it.copy(message = friendly(e)) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    private fun removeLocalEntry(id: Long) {
        val st = _ui.value
        val entries = st.entries.filterNot { it.id == id }
        applyData(st.meta, entries, offline = st.offline)
    }

    fun setNote(upc: String, expirationDate: String, note: String) {
        if (!canWrite) {
            _ui.update { it.copy(message = "Your permission level cannot edit spoilage notes.") }
            return
        }
        val trimmed = note.replace("\r\n", "\n").trim()
        if (trimmed.length > 1000) {
            _ui.update { it.copy(message = "Note is too long (max 1000 characters).") }
            return
        }
        val current = _ui.value.groups.firstOrNull { it.upc == upc && it.expirationDate == expirationDate }?.note ?: ""
        if (trimmed == current) {
            _ui.update { it.copy(message = "No changes to save.") }
            return
        }
        val opId = newOpId()
        val body = setNoteBody(upc, expirationDate, trimmed, opId)
        val path = "api/expirations/note"
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                if (!core.network.isOnline()) throw NetworkException("Offline")
                val raw = core.api.execute("POST", path, body)
                val saved = raw.str("note").ifBlank { trimmed }
                val updated = raw.opt("updated") == true || !raw.has("updated")
                updateLocalNote(upc, expirationDate, saved)
                _ui.update {
                    it.copy(
                        message = if (updated) "Note saved: $upc — expires $expirationDate." else "No changes to save."
                    )
                }
            } catch (e: NetworkException) {
                core.outbox.enqueueWithId("POST", path, body, opId)
                updateLocalNote(upc, expirationDate, trimmed)
                _ui.update { it.copy(message = "Note saved offline — queued for sync.") }
            } catch (e: ApiException) {
                _ui.update { it.copy(message = e.message) }
            } catch (e: Exception) {
                _ui.update { it.copy(message = friendly(e)) }
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    private fun updateLocalNote(upc: String, expirationDate: String, note: String) {
        val st = _ui.value
        val entries = st.entries.map {
            if (it.upc == upc && it.expirationDate == expirationDate) it.copy(note = note) else it
        }
        applyData(st.meta, entries, offline = st.offline)
    }

    fun auditStock(
        upc: String,
        expirationDate: String,
        shelf: Int,
        backstock: Int,
        onDone: (Boolean, String?) -> Unit
    ) {
        if (!canAudit) {
            onDone(false, "Admin permission is required to audit stock.")
            return
        }
        if (!core.network.isOnline()) {
            val msg = "Audit stock requires a connection."
            _ui.update { it.copy(message = msg) }
            onDone(false, msg)
            return
        }
        val opId = newOpId()
        val body = auditStockBody(upc, expirationDate, shelf, backstock, opId)
        viewModelScope.launch {
            _ui.update { it.copy(busy = true) }
            try {
                val raw = core.api.execute("POST", "api/expirations/audit-stock", body)
                val result = parseEntryResult(raw)
                val inv = inventoryMessage(result.inventory)
                val title = ui.value.groups.firstOrNull { it.upc == upc && it.expirationDate == expirationDate }?.displayTitle ?: upc
                _ui.update {
                    it.copy(
                        scanProduct = null,
                        message = "Stock audit saved: $title — expires $expirationDate · Shelf $shelf · Backstock $backstock.$inv"
                    )
                }
                loadData(showLoading = false)
                onDone(true, null)
            } catch (e: ApiException) {
                onDone(false, e.message)
            } catch (e: Exception) {
                onDone(false, friendly(e))
            } finally {
                _ui.update { it.copy(busy = false) }
            }
        }
    }

    // --------------------------------------------------------------- undo history

    fun openHistory() {
        if (!core.network.isOnline()) {
            _ui.update { it.copy(message = "Undo needs a connection.") }
            return
        }
        _ui.update { it.copy(historyOpen = true, historyLoading = true, historyError = null) }
        viewModelScope.launch {
            try {
                val fetched = core.api.getHistory("spoilage")
                _ui.update { it.copy(historyLoading = false, history = fetched.data) }
            } catch (e: Exception) {
                _ui.update { it.copy(historyLoading = false, historyError = friendly(e)) }
            }
        }
    }

    fun closeHistory() {
        _ui.update { it.copy(historyOpen = false, historyError = null) }
    }

    fun undoHistory(entry: HistoryEntry) {
        if (!core.network.isOnline()) {
            _ui.update { it.copy(historyError = "Undo needs a connection.") }
            return
        }
        _ui.update { it.copy(historyLoading = true, historyError = null) }
        viewModelScope.launch {
            try {
                core.api.execute("POST", "api/spoilage/undo", undoBody(entry.id, null, newOpId()))
                val fetched = core.api.getHistory("spoilage")
                _ui.update {
                    it.copy(
                        historyLoading = false,
                        history = fetched.data,
                        message = "Undid: ${entry.summary}"
                    )
                }
                loadData(showLoading = false)
            } catch (e: ApiException) {
                _ui.update { it.copy(historyLoading = false, historyError = e.message) }
            } catch (e: Exception) {
                _ui.update { it.copy(historyLoading = false, historyError = friendly(e)) }
            }
        }
    }

    private fun inventoryMessage(inv: JSONObject?): String {
        if (inv == null) return ""
        val err = inv.str("error")
        if (err.isNotBlank()) return " Barcode Inventory stock update failed: $err"
        if (inv.has("found") && !inv.optBoolean("found", true)) {
            return " Barcode Inventory row not found — stock was not updated."
        }
        if (inv.has("shelf_stock") || inv.has("quantity_on_hand")) {
            val updated = inv.optBoolean("updated", true)
            return " Barcode Inventory stock ${if (updated) "updated" else "in sync"}:" +
                " Shelf ${inv.int("shelf_stock")} · Backstock ${inv.int("back_stock")} · Total ${inv.int("quantity_on_hand")}."
        }
        return ""
    }

    private fun flushMessage(result: OutboxFlushResult): String {
        val parts = mutableListOf<String>()
        if (result.synced > 0) parts.add("synced ${result.synced}")
        if (result.dropped > 0) parts.add("dropped ${result.dropped} rejected")
        val text = "Queued changes: ${parts.joinToString(", ")}"
        return if (result.stopped) "$text · stopped (${result.error ?: "will retry"})" else text
    }

    private fun friendly(e: Exception): String = when (e) {
        is ApiException -> e.message
        is NetworkException -> e.message ?: "Offline"
        else -> e.message ?: "Unexpected error"
    }

    companion object {
        const val CACHE_META = "spoilage_meta"
        const val CACHE_ENTRIES = "spoilage_entries"
    }
}
