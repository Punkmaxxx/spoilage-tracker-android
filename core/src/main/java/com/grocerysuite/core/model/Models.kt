package com.grocerysuite.core.model

import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlin.math.max

// ---------------------------------------------------------------------------
// JSON helpers (org.json is built into Android; tests use the real org.json)
// ---------------------------------------------------------------------------

fun JSONObject.str(name: String, def: String = ""): String {
    if (!has(name) || isNull(name)) return def
    return optString(name, def)
}

fun JSONObject.int(name: String, def: Int = 0): Int {
    if (!has(name) || isNull(name)) return def
    return when (val v = opt(name)) {
        is Number -> v.toInt()
        is String -> v.trim().toIntOrNull() ?: def
        else -> def
    }
}

fun JSONObject.lng(name: String, def: Long = 0L): Long {
    if (!has(name) || isNull(name)) return def
    return when (val v = opt(name)) {
        is Number -> v.toLong()
        is String -> v.trim().toLongOrNull() ?: def
        else -> def
    }
}

fun JSONObject.dblOrNull(name: String): Double? {
    if (!has(name) || isNull(name)) return null
    return when (val v = opt(name)) {
        is Number -> v.toDouble()
        is String -> v.trim().toDoubleOrNull()
        else -> null
    }
}

fun JSONObject.bool(name: String, def: Boolean = false): Boolean {
    if (!has(name) || isNull(name)) return def
    return when (val v = opt(name)) {
        is Boolean -> v
        is Number -> v.toInt() != 0
        is String -> v.equals("true", true) || v == "1"
        else -> def
    }
}

fun JSONObject.putNullable(key: String, value: Any?): JSONObject {
    if (value == null) put(key, JSONObject.NULL) else put(key, value)
    return this
}

fun org.json.JSONArray.objects(): List<JSONObject> =
    (0 until length()).mapNotNull { optJSONObject(it) }

fun JSONObject.stringList(name: String): List<String> {
    val arr = optJSONArray(name) ?: return emptyList()
    return (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } }
}

// ---------------------------------------------------------------------------
// Auth / session
// ---------------------------------------------------------------------------

data class UserInfo(
    val username: String,
    val displayName: String,
    val role: String,
    val email: String = ""
)

data class Aisle(
    val slug: String,
    val label: String,
    val access: String = "read"
)

data class Permissions(
    val role: String = "readonly",
    val canRead: Boolean = true,
    val canExport: Boolean = true,
    val canCreateProducts: Boolean = false,
    val canWriteInventory: Boolean = false,
    val canAmendInventory: Boolean = false,
    val canRemoveStock: Boolean = false,
    val canResetStock: Boolean = false,
    val canImportData: Boolean = false,
    val canEditProductMetadata: Boolean = false,
    val canDeleteInventory: Boolean = false,
    val canRelookup: Boolean = false,
    val canManageDatabases: Boolean = false,
    val canAddCategory: Boolean = false,
    val canManageTasks: Boolean = false,
    val canManagePriceBatches: Boolean = false,
    val canManageCategoryChanges: Boolean = false,
    val canManageUsers: Boolean = false,
    val canManageAisles: Boolean = false,
    val canSyncWrite: Boolean = false,
    val canAuditCatalog: Boolean = true,
    val canAuditInventory: Boolean = false,
    val canWriteSpoilage: Boolean = false,
    val canDeleteSpoilage: Boolean = false,
    val canAuditStock: Boolean = false,
    val canManageRecipients: Boolean = false,
    val canSendReportEmail: Boolean = false,
    val canUseWorkflow: Boolean = true
)

data class SessionInfo(
    val authenticated: Boolean,
    val mustChangePassword: Boolean,
    val user: UserInfo?,
    val permissions: Permissions,
    val aislesRestricted: Boolean = false,
    val aisles: List<Aisle> = emptyList(),
    val viaToken: Boolean = false
)

fun parsePermissions(o: JSONObject?, role: String): Permissions {
    val writes = role == "admin" || role == "manager" || role == "staff"
    val manager = role == "admin" || role == "manager"
    val admin = role == "admin"
    if (o == null) {
        return Permissions(
            role = role,
            canCreateProducts = writes,
            canWriteInventory = writes,
            canAmendInventory = writes,
            canRemoveStock = writes,
            canResetStock = writes,
            canImportData = writes,
            canEditProductMetadata = manager,
            canDeleteInventory = manager,
            canRelookup = manager,
            canManageDatabases = admin,
            canAddCategory = admin,
            canManageTasks = manager,
            canManagePriceBatches = manager,
            canManageCategoryChanges = manager,
            canManageUsers = admin,
            canManageAisles = admin,
            canSyncWrite = admin,
            canAuditCatalog = true,
            canAuditInventory = writes,
            canWriteSpoilage = writes,
            canDeleteSpoilage = manager,
            canAuditStock = admin,
            canManageRecipients = admin,
            canSendReportEmail = admin
        )
    }
    return Permissions(
        role = role,
        canRead = o.bool("canRead", true),
        canExport = o.bool("canExport", true),
        canCreateProducts = o.bool("canCreateProducts", writes),
        canWriteInventory = o.bool("canWriteInventory", writes),
        canAmendInventory = o.bool("canAmendInventory", writes),
        canRemoveStock = o.bool("canRemoveStock", writes),
        canResetStock = o.bool("canResetStock", writes),
        canImportData = o.bool("canImportData", writes),
        canEditProductMetadata = o.bool("canEditProductMetadata", manager),
        canDeleteInventory = o.bool("canDeleteInventory", manager),
        canRelookup = o.bool("canRelookup", manager),
        canManageDatabases = o.bool("canManageDatabases", admin),
        canAddCategory = o.bool("canAddCategory", admin),
        canManageTasks = o.bool("canManageTasks", manager),
        canManagePriceBatches = o.bool("canManagePriceBatches", manager),
        canManageCategoryChanges = o.bool("canManageCategoryChanges", manager),
        canManageUsers = o.bool("canManageUsers", admin),
        canManageAisles = o.bool("canManageAisles", admin),
        canSyncWrite = o.bool("canSyncWrite", admin),
        canAuditCatalog = o.bool("canAuditCatalog", true),
        canAuditInventory = o.bool("canAuditInventory", writes),
        canWriteSpoilage = o.bool("canWriteSpoilage", writes),
        canDeleteSpoilage = o.bool("canDeleteSpoilage", manager),
        canAuditStock = o.bool("canAuditStock", admin),
        canManageRecipients = o.bool("canManageRecipients", admin),
        canSendReportEmail = o.bool("canSendReportEmail", admin),
        canUseWorkflow = o.bool("canUseWorkflow", true)
    )
}

fun parseSession(raw: JSONObject, forceAuthenticated: Boolean? = null): SessionInfo {
    val userObj = raw.optJSONObject("user")
    val user = userObj?.let {
        val username = it.str("username")
        UserInfo(
            username = username,
            displayName = it.str("display_name", username).ifBlank { username },
            role = it.str("role", "readonly"),
            email = it.str("email")
        )
    }
    val role = user?.role ?: raw.str("role", "readonly")
    val perms = parsePermissions(raw.optJSONObject("permissions"), role)
    val aisles = raw.optJSONArray("aisles")?.objects()?.map {
        val slug = it.str("slug")
        Aisle(slug = slug, label = it.str("label", slug).ifBlank { slug }, access = it.str("access", "read"))
    } ?: emptyList()
    val must = raw.bool("must_change_password", userObj?.bool("must_change_password", false) ?: false)
    val authenticated = forceAuthenticated ?: raw.bool("authenticated", user != null || raw.has("permissions"))
    return SessionInfo(
        authenticated = authenticated,
        mustChangePassword = must,
        user = user,
        permissions = perms,
        aislesRestricted = raw.bool("aisles_restricted", userObj?.bool("aisles_restricted", false) ?: false),
        aisles = aisles,
        viaToken = raw.bool("via_token", false)
    )
}

// ---------------------------------------------------------------------------
// Inventory
// ---------------------------------------------------------------------------

data class InventoryDatabase(
    val slug: String,
    val label: String,
    val count: Int = 0,
    val units: Int = 0,
    val sortOrder: Int = 0
)

data class Product(
    val dbSlug: String,
    val upc: String,
    val title: String = "",
    val brand: String = "",
    val vendor: String = "",
    val description: String = "",
    val category: String = "",
    val gpcCategory: String = "",
    val size: String = "",
    val imageUrl: String = "",
    val srp: Double? = null,
    val cost: Double? = null,
    val shelfStock: Int = 0,
    val backStock: Int = 0,
    val quantityOnHand: Int = 0,
    val discontinued: Boolean = false,
    val manuallyPopulated: Boolean = false,
    val allergens: String = "",
    val ingredients: String = "",
    val nutriments: String = "",
    val lookupStatus: String = "not_found",
    val lookupSources: String = "",
    val lastScannedAt: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
    val rev: Int = 0,
    val createdBy: String = "",
    val updatedBy: String = ""
) {
    val identified: Boolean get() = lookupStatus == "found" || manuallyPopulated
    val stockMismatch: Boolean get() = shelfStock + backStock != quantityOnHand
}

data class InventoryStats(
    val products: Int,
    val identified: Int,
    val units: Int
)

data class InventoryState(
    val databases: List<InventoryDatabase>,
    val categories: List<String>,
    val dbSlug: String,
    val allDatabases: Boolean,
    val products: List<Product>,
    val stats: InventoryStats,
    val rev: Int
)

data class LookupResult(
    val queued: Boolean = false,
    val attempted: Boolean = false,
    val found: Boolean = false,
    val source: String = "",
    val hadError: Boolean = false,
    val enqueued: Boolean = false
)

data class ScanResult(
    val product: Product?,
    val lookup: LookupResult,
    val auditIgnored: Boolean = false,
    val auditAdded: Boolean = false,
    val auditForced: Boolean = false
)

data class FieldConflict(
    val field: String,
    val label: String,
    val baseValue: String,
    val currentValue: String,
    val updatedBy: String
)

data class ConflictInfo(
    val message: String,
    val product: Product? = null,
    val entry: EntryLot? = null,
    val conflicts: List<FieldConflict> = emptyList(),
    val currentRev: Int? = null,
    val updatedBy: String = "",
    val raw: JSONObject? = null
)

data class HistoryEntry(
    val id: Long,
    val action: String,
    val target: String,
    val summary: String,
    val actor: String,
    val createdAt: String
)

data class BulkItemResult(
    val dbSlug: String,
    val upc: String,
    val status: String,
    val message: String = "",
    val product: Product? = null
)

fun parseInventoryDatabase(o: JSONObject): InventoryDatabase = InventoryDatabase(
    slug = o.str("slug"),
    label = o.str("label").ifBlank { o.str("slug") },
    count = o.int("count"),
    units = o.int("units"),
    sortOrder = o.int("sort_order")
)

fun parseProduct(o: JSONObject?): Product? {
    if (o == null) return null
    return Product(
        dbSlug = o.str("db_slug"),
        upc = o.str("upc"),
        title = o.str("title"),
        brand = o.str("brand"),
        vendor = o.str("vendor"),
        description = o.str("description"),
        category = o.str("category"),
        gpcCategory = o.str("gpc_category"),
        size = o.str("size"),
        imageUrl = o.str("image_url"),
        srp = o.dblOrNull("srp"),
        cost = o.dblOrNull("cost"),
        shelfStock = o.int("shelf_stock"),
        backStock = o.int("back_stock"),
        quantityOnHand = o.int("quantity_on_hand"),
        discontinued = if (o.has("discontinued")) o.bool("discontinued") else o.int("discontinued") != 0,
        manuallyPopulated = if (o.has("manually_populated")) o.bool("manually_populated") else o.int("manually_populated") != 0,
        allergens = o.str("allergens"),
        ingredients = o.str("ingredients"),
        nutriments = o.str("nutriments"),
        lookupStatus = o.str("lookup_status", "not_found"),
        lookupSources = o.str("lookup_sources"),
        lastScannedAt = o.str("last_scanned_at"),
        createdAt = o.str("created_at"),
        updatedAt = o.str("updated_at"),
        rev = o.int("rev"),
        createdBy = o.str("created_by"),
        updatedBy = o.str("updated_by")
    )
}

fun parseInventoryState(raw: JSONObject): InventoryState {
    val databases = raw.optJSONArray("databases")?.objects()?.map { parseInventoryDatabase(it) } ?: emptyList()
    val products = raw.optJSONArray("products")?.objects()?.mapNotNull { parseProduct(it) } ?: emptyList()
    val stats = raw.optJSONObject("stats")
    return InventoryState(
        databases = databases,
        categories = raw.stringList("categories"),
        dbSlug = raw.str("db_slug"),
        allDatabases = raw.bool("all_databases"),
        products = products,
        stats = InventoryStats(
            products = stats?.int("products", products.size) ?: products.size,
            identified = stats?.int("identified", products.count { it.identified }) ?: products.count { it.identified },
            units = stats?.int("units", products.sumOf { it.quantityOnHand }) ?: products.sumOf { it.quantityOnHand }
        ),
        rev = raw.int("rev")
    )
}

fun parseLookup(o: JSONObject?): LookupResult {
    if (o == null) return LookupResult()
    return LookupResult(
        queued = o.bool("queued"),
        attempted = o.bool("attempted"),
        found = o.bool("found"),
        source = o.str("source"),
        hadError = o.bool("had_error"),
        enqueued = o.bool("enqueued")
    )
}

fun parseScanResult(raw: JSONObject): ScanResult {
    val audit = raw.optJSONObject("audit")
    return ScanResult(
        product = parseProduct(raw.optJSONObject("product")),
        lookup = parseLookup(raw.optJSONObject("lookup")),
        auditIgnored = audit?.bool("ignored") ?: false,
        auditAdded = audit?.bool("added") ?: false,
        auditForced = audit?.bool("forced") ?: false
    )
}

fun parseConflict(raw: JSONObject): ConflictInfo {
    val conflictObj = raw.optJSONObject("conflict")
    val product = parseProduct(raw.optJSONObject("product"))
    val entry = parseEntry(raw.optJSONObject("entry"))
    val conflicts = raw.optJSONArray("conflicts")?.objects()?.map {
        FieldConflict(
            field = it.str("field"),
            label = it.str("label", it.str("field")),
            baseValue = valueLabel(it.opt("base_value")),
            currentValue = valueLabel(it.opt("current_value")),
            updatedBy = it.str("updated_by")
        )
    } ?: emptyList()
    val currentRev = conflictObj?.let { if (it.has("current_rev")) it.int("current_rev") else null }
    val updatedBy = conflictObj?.str("updated_by")?.ifBlank {
        conflicts.firstOrNull()?.updatedBy ?: ""
    } ?: ""
    return ConflictInfo(
        message = raw.str("message", "Changed on another device."),
        product = product,
        entry = entry,
        conflicts = conflicts,
        currentRev = currentRev,
        updatedBy = updatedBy,
        raw = raw
    )
}

private fun valueLabel(v: Any?): String {
    if (v == null || v == JSONObject.NULL) return "—"
    return v.toString()
}

fun parseHistory(raw: JSONObject): List<HistoryEntry> =
    raw.optJSONArray("entries")?.objects()?.map {
        HistoryEntry(
            id = it.lng("id"),
            action = it.str("action"),
            target = it.str("target"),
            summary = it.str("summary"),
            actor = it.str("actor"),
            createdAt = it.str("created_at")
        )
    } ?: emptyList()

fun parseBulkResults(raw: JSONObject): List<BulkItemResult> =
    raw.optJSONArray("results")?.objects()?.map {
        BulkItemResult(
            dbSlug = it.str("db_slug"),
            upc = it.str("upc"),
            status = it.str("status", "unknown"),
            message = it.str("message"),
            product = parseProduct(it.optJSONObject("product"))
        )
    } ?: emptyList()

// ---------------------------------------------------------------------------
// Spoilage
// ---------------------------------------------------------------------------

data class MetaInfo(
    val today: String,
    val tz: String,
    val labels: List<Pair<String, Int>> = emptyList(),
    val productCount: Int = 0,
    val reportDays: Int = 6,
    val redFlagUnits: Int = 12,
    val redFlagDays: List<Int> = listOf(3, 4)
)

data class ReferenceProduct(
    val upc: String,
    val title: String = "",
    val brand: String = "",
    val category: String = "",
    val size: String = "",
    val source: String = ""
)

data class EntryLot(
    val id: Long,
    val upc: String,
    val expirationDate: String,
    val quantity: Int,
    val sourceDb: String = "",
    val location: String = "backstock",
    val entryMode: String = "delivery",
    val thrownAway: Int = 0,
    val note: String = "",
    val recordedAt: String = "",
    val updatedAt: String = "",
    val rev: Int = 0,
    val createdBy: String = "",
    val updatedBy: String = "",
    val title: String = "",
    val brand: String = "",
    val category: String = "",
    val size: String = "",
    val source: String = "",
    val remainingQuantity: Int = max(0, quantity - thrownAway),
    val shortDated: Boolean = false,
    val deletedAt: String = "",
    val daysLeft: Int = 0
)

data class EntryResult(
    val entry: EntryLot?,
    val inventory: JSONObject? = null,
    val notices: List<String> = emptyList(),
    val entries: List<EntryLot> = emptyList(),
    val shortDated: Boolean = false,
    val task: JSONObject? = null
)

data class CheckResult(
    val units: Int,
    val lots: Int,
    val entries: List<EntryLot> = emptyList(),
    val inventory: JSONObject? = null
)

data class StockInfo(
    val upc: String,
    val shelfStock: Int = 0,
    val backStock: Int = 0,
    val quantityOnHand: Int = 0,
    val total: Int = 0,
    val lots: Int = 0,
    val hasData: Boolean = false,
    val source: String = ""
)

enum class ExpiryTone { RED, ORANGE, YELLOW, GREEN, NEUTRAL }

data class ExpiryState(
    val label: String,
    val tone: ExpiryTone,
    val daysUntil: Int
)

data class GroupedEntry(
    val key: String,
    val upc: String,
    val expirationDate: String,
    val title: String,
    val brand: String,
    val category: String,
    val size: String,
    val sourceDb: String,
    val lots: List<EntryLot>,
    val shelfQuantity: Int,
    val shelfThrown: Int,
    val shelfRemaining: Int,
    val backQuantity: Int,
    val backThrown: Int,
    val backRemaining: Int,
    val quantity: Int,
    val thrownAway: Int,
    val remaining: Int,
    val note: String,
    val notes: List<String>,
    val ids: List<Long>,
    val daysUntil: Int,
    val expiry: ExpiryState
) {
    val displayTitle: String get() = title.ifBlank { upc }
    val fullyThrownAway: Boolean
        get() = remaining <= 0 && (thrownAway > 0 || lots.any { it.entryMode.lowercase() == "spoilage" })
}

data class ShortDateItem(
    val upc: String,
    val title: String,
    val brand: String = "",
    val sourceDb: String = "",
    val units: Int,
    val dates: List<String> = emptyList(),
    val days: List<Int> = emptyList()
)

data class StockSplit(val shelf: Int, val back: Int)

/** Signed stock split rule: negative totals carry in shelf with back=0; non-negative keeps the old back split. */
fun stockSplitForTotal(total: Int, oldBack: Int): StockSplit {
    if (total < 0) return StockSplit(shelf = total, back = 0)
    val back = maxOf(0, minOf(oldBack, total))
    return StockSplit(shelf = total - back, back = back)
}

data class RedFlagItem(
    val upc: String,
    val title: String,
    val brand: String = "",
    val sourceDb: String = "",
    val units: Int,
    val dates: List<String> = emptyList(),
    val days: List<Int> = emptyList()
)

data class DayBucket(
    val date: String,
    val label: String,
    val units: Int,
    val groups: Int
)

fun parseMeta(raw: JSONObject): MetaInfo {
    val labels = raw.optJSONArray("labels")?.objects()?.map {
        it.str("label", it.str("source")) to it.int("count")
    }?.sortedWith(compareBy({ it.first.lowercase() }, { it.first })) ?: emptyList()
    val redFlagDays = raw.optJSONArray("red_flag_days")?.let { arr ->
        (0 until arr.length()).mapNotNull { arr.optInt(it, 0).takeIf { v -> v >= 0 } }
    }?.takeIf { it.isNotEmpty() } ?: listOf(3, 4)
    return MetaInfo(
        today = raw.str("today", LocalDate.now().toString()),
        tz = raw.str("tz", "America/New_York"),
        labels = labels,
        productCount = raw.int("product_count"),
        reportDays = raw.int("report_days", 6),
        redFlagUnits = raw.int("red_flag_units", 12).coerceAtLeast(1),
        redFlagDays = redFlagDays
    )
}

fun parseReferenceProduct(raw: JSONObject): ReferenceProduct {
    val p = raw.optJSONObject("product") ?: raw
    return ReferenceProduct(
        upc = p.str("upc"),
        title = p.str("title"),
        brand = p.str("brand"),
        category = p.str("category"),
        size = p.str("size"),
        source = p.str("source")
    )
}

fun parseEntry(o: JSONObject?): EntryLot? {
    if (o == null) return null
    val quantity = o.int("quantity")
    val thrown = o.int("thrown_away")
    val remaining = if (o.has("remaining_quantity")) o.int("remaining_quantity", max(0, quantity - thrown)) else max(0, quantity - thrown)
    val location = o.str("location", "backstock").ifBlank { "backstock" }
    return EntryLot(
        id = o.lng("id"),
        upc = o.str("upc"),
        expirationDate = o.str("expiration_date"),
        quantity = quantity,
        sourceDb = o.str("source_db").ifBlank { o.str("product_source") },
        location = if (location == "shelf") "shelf" else "backstock",
        entryMode = o.str("entry_mode", "delivery"),
        thrownAway = thrown,
        note = o.str("note"),
        recordedAt = o.str("recorded_at"),
        updatedAt = o.str("updated_at"),
        rev = o.int("rev"),
        createdBy = o.str("created_by"),
        updatedBy = o.str("updated_by"),
        title = o.str("title"),
        brand = o.str("brand"),
        category = o.str("category"),
        size = o.str("size"),
        source = o.str("product_source", o.str("source")),
        remainingQuantity = remaining,
        shortDated = o.bool("short_dated"),
        deletedAt = o.str("deleted_at"),
        daysLeft = o.int("days_left")
    )
}

fun parseEntries(raw: JSONObject): List<EntryLot> =
    raw.optJSONArray("entries")?.objects()?.mapNotNull { parseEntry(it) } ?: emptyList()

fun parseEntryResult(raw: JSONObject): EntryResult {
    val notices = raw.optJSONArray("notices")?.let { arr ->
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let { n -> n.str("label", n.str("field")) } }
    } ?: emptyList()
    return EntryResult(
        entry = parseEntry(raw.optJSONObject("entry")),
        inventory = raw.optJSONObject("inventory"),
        notices = notices,
        entries = raw.optJSONArray("entries")?.objects()?.mapNotNull { parseEntry(it) } ?: emptyList(),
        shortDated = raw.bool("short_dated"),
        task = raw.optJSONObject("task")
    )
}

fun parseCheckResult(raw: JSONObject): CheckResult = CheckResult(
    units = raw.int("units"),
    lots = raw.int("lots", raw.optJSONArray("entries")?.length() ?: 0),
    entries = raw.optJSONArray("entries")?.objects()?.mapNotNull { parseEntry(it) } ?: emptyList(),
    inventory = raw.optJSONObject("inventory")
)

fun parseStockInfo(raw: JSONObject): StockInfo = StockInfo(
    upc = raw.str("upc"),
    shelfStock = raw.int("shelf_stock"),
    backStock = raw.int("back_stock"),
    quantityOnHand = raw.int("quantity_on_hand"),
    total = raw.int("total", raw.int("quantity_on_hand")),
    lots = raw.int("lots"),
    hasData = raw.bool("has_data"),
    source = raw.str("source")
)

fun daysUntil(expirationDate: String, today: String): Int? {
    return try {
        val exp = LocalDate.parse(expirationDate)
        val base = LocalDate.parse(today)
        (exp.toEpochDay() - base.toEpochDay()).toInt()
    } catch (_: DateTimeParseException) {
        null
    }
}

/** Delivery check-in red warning applies at 8 days or fewer (inclusive, including already expired). */
fun isShortDatedDate(expirationDate: String, today: String): Boolean {
    val days = daysUntil(expirationDate.trim(), today.trim()) ?: return false
    return days <= 8
}

fun parseExpiryState(expirationDate: String, today: String): ExpiryState {
    val days = try {
        val exp = LocalDate.parse(expirationDate)
        val base = LocalDate.parse(today)
        (exp.toEpochDay() - base.toEpochDay()).toInt()
    } catch (_: DateTimeParseException) {
        return ExpiryState(expirationDate.ifBlank { "No date" }, ExpiryTone.NEUTRAL, 0)
    }
    return when {
        days < 0 -> ExpiryState("Expired", ExpiryTone.RED, days)
        days == 0 -> ExpiryState("Today", ExpiryTone.RED, days)
        days == 1 -> ExpiryState("Tomorrow", ExpiryTone.ORANGE, days)
        days == 2 -> ExpiryState("In 2 days", ExpiryTone.ORANGE, days)
        days <= 7 -> ExpiryState("In $days days", ExpiryTone.YELLOW, days)
        else -> ExpiryState("In $days days", ExpiryTone.GREEN, days)
    }
}

fun groupEntries(entries: List<EntryLot>, today: String): List<GroupedEntry> {
    val map = LinkedHashMap<String, MutableList<EntryLot>>()
    for (entry in entries) {
        val key = "${entry.upc}|${entry.expirationDate}"
        map.getOrPut(key) { mutableListOf() }.add(entry)
    }
    val out = map.map { (key, lots) ->
        val sortedLots = lots.sortedWith(compareBy({ if (it.location == "shelf") 0 else 1 }, { it.id }))
        val shelfLots = sortedLots.filter { it.location == "shelf" }
        val backLots = sortedLots.filter { it.location != "shelf" }
        val notes = LinkedHashSet<String>()
        for (lot in sortedLots) if (lot.note.isNotBlank()) notes.add(lot.note.trim())
        val first = sortedLots.first()
        val days = try {
            val exp = LocalDate.parse(first.expirationDate)
            val base = LocalDate.parse(today)
            (exp.toEpochDay() - base.toEpochDay()).toInt()
        } catch (_: DateTimeParseException) { 0 }
        val expiry = parseExpiryState(first.expirationDate, today)
        GroupedEntry(
            key = key,
            upc = first.upc,
            expirationDate = first.expirationDate,
            title = first.title,
            brand = first.brand,
            category = first.category,
            size = first.size,
            sourceDb = first.sourceDb,
            lots = sortedLots,
            shelfQuantity = shelfLots.sumOf { it.quantity },
            shelfThrown = shelfLots.sumOf { it.thrownAway },
            shelfRemaining = shelfLots.sumOf { it.remainingQuantity },
            backQuantity = backLots.sumOf { it.quantity },
            backThrown = backLots.sumOf { it.thrownAway },
            backRemaining = backLots.sumOf { it.remainingQuantity },
            quantity = sortedLots.sumOf { it.quantity },
            thrownAway = sortedLots.sumOf { it.thrownAway },
            remaining = sortedLots.sumOf { it.remainingQuantity },
            note = notes.joinToString(" · "),
            notes = notes.toList(),
            ids = sortedLots.map { it.id },
            daysUntil = days,
            expiry = expiry
        )
    }
    return out.sortedWith(compareBy({ it.expirationDate }, { it.title.lowercase() }, { it.upc }))
}

fun shortDateItems(entries: List<EntryLot>, today: String): List<ShortDateItem> {
    data class Acc(val upc: String, var title: String = "", var brand: String = "", var source: String = "", var units: Int = 0, val dates: MutableSet<String> = LinkedHashSet(), val days: MutableSet<Int> = LinkedHashSet())
    val acc = LinkedHashMap<String, Acc>()
    for (e in entries) {
        if (!e.shortDated) continue
        if (e.entryMode.lowercase() == "spoilage") continue
        val qty = max(0, e.quantity - e.thrownAway)
        if (qty <= 0) continue
        if (e.upc.isBlank()) continue
        val a = acc.getOrPut(e.upc) { Acc(e.upc) }
        if (a.title.isBlank()) a.title = e.title
        if (a.brand.isBlank()) a.brand = e.brand
        if (a.source.isBlank()) a.source = e.sourceDb
        a.units += qty
        if (e.expirationDate.isNotBlank()) a.dates.add(e.expirationDate)
        val d = daysUntil(e.expirationDate, today)
        if (d != null) a.days.add(d)
    }
    return acc.values.map {
        ShortDateItem(it.upc, it.title, it.brand, it.source, it.units, it.dates.toList().sorted(), it.days.toList().sorted())
    }.sortedWith(compareBy({ it.dates.firstOrNull().orEmpty() }, { it.title.lowercase() }, { it.upc }))
}

fun shortDateDescription(f: ShortDateItem): String {
    val dates = f.dates.joinToString(", ")
    val whenText = when {
        f.days.isEmpty() -> ""
        f.days[0] < 0 -> "expired ${kotlin.math.abs(f.days[0])} days ago"
        f.days[0] == 0 -> "expires today"
        else -> "expires in ${f.days[0]} day(s)"
    }
    val extra = listOf(f.brand, f.sourceDb).filter { it.isNotBlank() }.joinToString(" · ")
    var line = "${f.title.ifBlank { "(unknown product)" }} — ${f.units} units" +
        (if (whenText.isNotEmpty()) " ($whenText)" else "") + " — UPC ${f.upc}"
    if (dates.isNotEmpty()) line += " ($dates)"
    if (extra.isNotEmpty()) line += " · $extra"
    return line
}

fun redFlagItems(groups: List<GroupedEntry>, meta: MetaInfo): List<RedFlagItem> {
    data class Acc(val upc: String, var title: String = "", var brand: String = "", var source: String = "", var units: Int = 0, val dates: MutableSet<String> = LinkedHashSet(), val days: MutableSet<Int> = LinkedHashSet())
    val acc = LinkedHashMap<String, Acc>()
    for (g in groups) {
        if (g.remaining <= 0) continue
        if (g.daysUntil !in meta.redFlagDays) continue
        val a = acc.getOrPut(g.upc) { Acc(g.upc) }
        if (a.title.isBlank()) a.title = g.title
        if (a.brand.isBlank()) a.brand = g.brand
        if (a.source.isBlank()) a.source = g.sourceDb
        a.units += g.remaining
        a.dates.add(g.expirationDate)
        a.days.add(g.daysUntil)
    }
    return acc.values.filter { it.units >= meta.redFlagUnits }.map {
        RedFlagItem(it.upc, it.title, it.brand, it.source, it.units, it.dates.toList().sorted(), it.days.toList().sorted())
    }.sortedWith(compareByDescending<RedFlagItem> { it.units }.thenBy { it.title.lowercase() }.thenBy { it.upc })
}

fun dayBuckets(groups: List<GroupedEntry>, meta: MetaInfo): List<DayBucket> {
    val base = try { LocalDate.parse(meta.today) } catch (_: DateTimeParseException) { LocalDate.now() }
    return (0 until 7).map { offset ->
        val date = base.plusDays(offset.toLong()).toString()
        val matching = groups.filter { it.expirationDate == date && it.remaining > 0 }
        val label = when (offset) {
            0 -> "Today"
            1 -> "Tomorrow"
            else -> date.substring(5)
        }
        DayBucket(date, label, matching.sumOf { it.remaining }, matching.size)
    }
}

fun buildReportText(
    groups: List<GroupedEntry>,
    meta: MetaInfo,
    flags: List<RedFlagItem>,
    shortFlags: List<ShortDateItem> = emptyList()
): String {
    val sb = StringBuilder()
    sb.append("Spoilage report — ${meta.today} (${meta.tz})\n")
    sb.append("Upcoming expirations (next ${meta.reportDays + 1} days):\n")
    val upcoming = groups.filter { it.remaining > 0 && it.daysUntil in 0..meta.reportDays }
    if (upcoming.isEmpty()) {
        sb.append("  None\n")
    } else {
        for (g in upcoming) {
            sb.append("  • ${g.displayTitle} (UPC ${g.upc}) — expires ${g.expirationDate}")
            sb.append(" — remaining ${g.remaining} unit(s) (S ${g.shelfRemaining} · B ${g.backRemaining})")
            if (g.note.isNotBlank()) sb.append(" — note: ${g.note}")
            sb.append("\n")
        }
    }
    if (flags.isNotEmpty()) {
        sb.append("\nRed flags (expiring in ${meta.redFlagDays.joinToString("/")}, >= ${meta.redFlagUnits} units):\n")
        for (f in flags) {
            sb.append("  🚩 ${f.title.ifBlank { f.upc }} — ${f.units} units — UPC ${f.upc}")
            if (f.dates.isNotEmpty()) sb.append(" (${f.dates.joinToString(", ")})")
            sb.append("\n")
        }
    }
    if (shortFlags.isNotEmpty()) {
        sb.append("\n🚩 SHORT-DATED DELIVERY — contact vendor for credit\n")
        for (f in shortFlags) sb.append("  🚩 ${shortDateDescription(f)}\n")
    }
    return sb.toString().trimEnd()
}
