package com.grocerysuite.core.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

// Request body builders for every mutation. Shared by direct calls and the
// offline outbox so retries send the exact same body with the same op_id.

fun newOpId(): String =
    "op_${System.currentTimeMillis().toString(36)}_${UUID.randomUUID().toString().replace("-", "").take(10)}"

fun inventoryScanBody(
    db: String,
    upc: String,
    delta: Int = 1,
    audit: Boolean = false,
    baseRev: Int? = null,
    force: Boolean = false,
    opId: String = newOpId()
): JSONObject {
    val body = JSONObject()
        .put("db", db)
        .put("upc", upc)
        .put("quantity_delta", delta)
        .put("op_id", opId)
    if (baseRev != null) body.put("base_rev", baseRev)
    if (force) body.put("force", true)
    if (audit) body.put("audit", true)
    return body
}

fun patchProductBody(
    changed: JSONObject,
    baseFields: JSONObject,
    baseRev: Int,
    force: Boolean = false,
    opId: String = newOpId()
): JSONObject {
    val body = JSONObject()
    val it = changed.keys()
    while (it.hasNext()) {
        val k = it.next()
        body.put(k, changed.get(k))
    }
    body.put("base_rev", baseRev)
    body.put("base_fields", baseFields)
    body.put("op_id", opId)
    if (force) body.put("force", true)
    return body
}

fun deleteProductBody(baseRev: Int, force: Boolean = false, opId: String = newOpId()): JSONObject {
    val body = JSONObject().put("base_rev", baseRev).put("op_id", opId)
    if (force) body.put("force", true)
    return body
}

fun relookupBody(db: String, upc: String, opId: String = newOpId()): JSONObject =
    JSONObject().put("db", db).put("upc", upc).put("op_id", opId)

fun quantityBatchBody(items: List<JSONObject>, opId: String = newOpId()): JSONObject {
    val arr = JSONArray()
    items.forEach { arr.put(it) }
    return JSONObject().put("items", arr).put("op_id", opId)
}

fun bulkQtyItem(
    dbSlug: String,
    upc: String,
    quantityOnHand: Int,
    shelfStock: Int? = null,
    backStock: Int? = null,
    baseFields: JSONObject? = null
): JSONObject {
    val item = JSONObject()
        .put("db_slug", dbSlug)
        .put("upc", upc)
        .put("quantity_on_hand", quantityOnHand)
    if (shelfStock != null) item.put("shelf_stock", shelfStock)
    if (backStock != null) item.put("back_stock", backStock)
    if (baseFields != null) item.put("base_fields", baseFields)
    return item
}

fun moveProductBody(
    fromDb: String,
    toDb: String,
    baseRev: Int? = null,
    force: Boolean = false,
    opId: String = newOpId()
): JSONObject {
    val body = JSONObject()
        .put("from_db", fromDb)
        .put("to_db", toDb)
        .put("op_id", opId)
    if (baseRev != null) body.put("base_rev", baseRev)
    if (force) body.put("force", true)
    return body
}

fun undoBody(historyId: Long, db: String? = null, opId: String = newOpId()): JSONObject {
    val body = JSONObject().put("id", historyId).put("op_id", opId)
    if (!db.isNullOrBlank()) body.put("db", db)
    return body
}

fun createEntryBody(
    upc: String,
    expirationDate: String,
    quantity: Int,
    location: String,
    thrownAway: Int? = null,
    note: String? = null,
    opId: String = newOpId()
): JSONObject {
    val body = JSONObject()
        .put("upc", upc)
        .put("expiration_date", expirationDate)
        .put("quantity", quantity)
        .put("location", location)
        .put("op_id", opId)
    if (thrownAway != null) body.put("thrown_away", thrownAway)
    if (!note.isNullOrEmpty()) body.put("note", note)
    return body
}

/** Atomic split delivery check-in: shelf + backstock entered together (at least one > 0). */
fun deliverySplitBody(
    upc: String,
    expirationDate: String,
    shelf: Int,
    backstock: Int,
    note: String? = null,
    opId: String = newOpId()
): JSONObject {
    val body = JSONObject()
        .put("upc", upc)
        .put("expiration_date", expirationDate)
        .put("shelf", shelf)
        .put("backstock", backstock)
        .put("op_id", opId)
    if (!note.isNullOrEmpty()) body.put("note", note)
    return body
}

fun restoreTrashBody(id: Long, opId: String = newOpId()): JSONObject =
    JSONObject().put("id", id).put("op_id", opId)

fun inventoryCheckBody(
    upc: String,
    location: String,
    lots: List<Pair<String, Int>>,
    opId: String = newOpId()
): JSONObject {
    val arr = JSONArray()
    for ((date, qty) in lots) {
        arr.put(JSONObject().put("expiration_date", date).put("quantity", qty))
    }
    return JSONObject()
        .put("upc", upc)
        .put("location", location)
        .put("lots", arr)
        .put("op_id", opId)
}

fun patchEntryBody(
    changed: JSONObject,
    baseFields: JSONObject,
    baseRev: Int,
    force: Boolean = false,
    opId: String = newOpId()
): JSONObject {
    val body = JSONObject()
    val it = changed.keys()
    while (it.hasNext()) {
        val k = it.next()
        body.put(k, changed.get(k))
    }
    body.put("base_rev", baseRev)
    body.put("base_fields", baseFields)
    body.put("op_id", opId)
    if (force) body.put("force", true)
    return body
}

fun deleteEntryBody(baseRev: Int, force: Boolean = false, opId: String = newOpId()): JSONObject {
    val body = JSONObject().put("base_rev", baseRev).put("op_id", opId)
    if (force) body.put("force", true)
    return body
}

fun setNoteBody(
    upc: String,
    expirationDate: String,
    note: String,
    opId: String = newOpId()
): JSONObject = JSONObject()
    .put("upc", upc)
    .put("expiration_date", expirationDate)
    .put("note", note)
    .put("op_id", opId)

fun auditStockBody(
    upc: String,
    expirationDate: String,
    shelf: Int,
    backstock: Int,
    opId: String = newOpId()
): JSONObject = JSONObject()
    .put("upc", upc)
    .put("expiration_date", expirationDate)
    .put("shelf", shelf)
    .put("backstock", backstock)
    .put("op_id", opId)
