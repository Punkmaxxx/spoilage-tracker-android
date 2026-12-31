package com.grocerysuite.spoilage

import com.grocerysuite.core.model.EntryLot
import com.grocerysuite.core.model.daysUntil
import org.json.JSONArray
import org.json.JSONObject

private val EXPORT_FIELDS = listOf(
    "upc", "title", "brand", "category", "size",
    "location", "entry_mode", "thrown_away", "remaining_quantity",
    "expiration_date", "days_until", "status",
    "quantity", "source_db", "note", "recorded_at", "updated_at", "id"
)

private fun statusLabel(days: Int): String = when {
    days < 0 -> "Expired ${-days}d"
    days == 0 -> "Today"
    days == 1 -> "Tomorrow"
    days == 2 -> "In 2 days"
    else -> "In $days days"
}

private fun csvCell(value: String): String {
    var s = value
    // Neutralize spreadsheet formulas (CSV injection) before quoting.
    if (Regex("^[=+\\-@\\t\\r]").containsMatchIn(s) || Regex("^\\s*[=+\\-@]").containsMatchIn(s)) s = "'$s"
    if (Regex("[\",\\n\\r]").containsMatchIn(s)) s = "\"" + s.replace("\"", "\"\"") + "\""
    return s
}

/** Builds the CSV/JSON export matching the web/desktop columns and filename pattern. */
fun buildSpoilageExport(
    entries: List<EntryLot>,
    today: String,
    fmt: String,
    selected: Boolean = false
): Pair<String, String>? {
    if (entries.isEmpty()) return null
    val sorted = entries.sortedWith(compareBy({ it.expirationDate }, { it.id }))
    val stamp = today.replace("-", "")
    val rows = sorted.map { e ->
        val days = daysUntil(e.expirationDate, today) ?: 0
        val thrown = maxOf(0, e.thrownAway)
        val remaining = maxOf(0, e.quantity - thrown)
        JSONObject()
            .put("upc", e.upc)
            .put("title", e.title)
            .put("brand", e.brand)
            .put("category", e.category)
            .put("size", e.size)
            .put("location", e.location.ifBlank { "backstock" })
            .put("entry_mode", e.entryMode.ifBlank { "delivery" })
            .put("thrown_away", thrown)
            .put("remaining_quantity", remaining)
            .put("expiration_date", e.expirationDate)
            .put("days_until", days)
            .put("status", statusLabel(days))
            .put("quantity", e.quantity)
            .put("source_db", e.sourceDb)
            .put("note", e.note)
            .put("recorded_at", e.recordedAt)
            .put("updated_at", e.updatedAt)
            .put("id", e.id)
    }
    val prefix = if (selected) "spoilage-selected" else "spoilage"
    return if (fmt == "json") {
        val arr = JSONArray()
        rows.forEach { arr.put(it) }
        "${prefix}-$stamp.json" to arr.toString(2)
    } else {
        val lines = mutableListOf(EXPORT_FIELDS.joinToString(","))
        for (r in rows) {
            lines.add(
                EXPORT_FIELDS.joinToString(",") { key ->
                    val value = r.opt(key)
                    csvCell(if (value == null || value == JSONObject.NULL) "" else value.toString())
                }
            )
        }
        "${prefix}-$stamp.csv" to (lines.joinToString("\n") + "\n")
    }
}
