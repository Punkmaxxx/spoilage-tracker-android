package com.grocerysuite.core.model

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreModelTest {
    @Test
    fun stockSplitForTotalPreservesBackstockAndHandlesNegativeTotals() {
        assertEquals(StockSplit(shelf = 7, back = 3), stockSplitForTotal(10, 3))
        assertEquals(StockSplit(shelf = 0, back = 2), stockSplitForTotal(2, 5))
        assertEquals(StockSplit(shelf = 1, back = 3), stockSplitForTotal(4, 3))
        assertEquals(StockSplit(shelf = -6, back = 0), stockSplitForTotal(-6, 4))
        assertEquals(StockSplit(shelf = 0, back = 0), stockSplitForTotal(0, 5))
    }

    @Test
    fun shortDatedRuleIsEightDaysInclusiveIncludingExpired() {
        val today = "2026-01-10"
        assertEquals(0, daysUntil(today, today))
        assertEquals(8, daysUntil("2026-01-18", today))
        assertTrue(isShortDatedDate("2026-01-18", today))
        assertFalse(isShortDatedDate("2026-01-19", today))
        assertTrue(isShortDatedDate("2026-01-09", today))
        assertTrue(isShortDatedDate("2025-12-31", today))
        assertNull(daysUntil("not-a-date", today))
        assertFalse(isShortDatedDate("not-a-date", today))
    }

    @Test
    fun parseMetaSortsLabelsCaseInsensitively() {
        val labels = JSONArray()
            .put(JSONObject().put("label", "Produce").put("count", 3))
            .put(JSONObject().put("label", "dairy").put("count", 2))
            .put(JSONObject().put("label", "Bakery").put("count", 1))
        val raw = JSONObject()
            .put("today", "2026-01-10")
            .put("tz", "America/New_York")
            .put("labels", labels)
        val meta = parseMeta(raw)
        assertEquals(listOf("Bakery" to 1, "dairy" to 2, "Produce" to 3), meta.labels)
    }

    @Test
    fun shortDateItemsCollectOnlyShortDatedDeliveryStock() {
        val lots = listOf(
            EntryLot(id = 1, upc = "000111", expirationDate = "2026-01-15", quantity = 4,
                title = "Yogurt", sourceDb = "dairy", remainingQuantity = 4, shortDated = true),
            EntryLot(id = 2, upc = "000222", expirationDate = "2026-01-15", quantity = 2,
                title = "Chips", sourceDb = "snacks", remainingQuantity = 2, shortDated = false),
            EntryLot(id = 3, upc = "000333", expirationDate = "2026-01-12", quantity = 3, thrownAway = 3,
                title = "Old juice", sourceDb = "beverages", remainingQuantity = 0, shortDated = true),
            EntryLot(id = 4, upc = "000444", expirationDate = "2026-01-12", quantity = 2,
                entryMode = "spoilage", title = "Marker", sourceDb = "dairy", remainingQuantity = 2, shortDated = true)
        )
        val items = shortDateItems(lots, "2026-01-10")
        assertEquals(1, items.size)
        assertEquals("Yogurt", items[0].title)
        assertEquals(4, items[0].units)
    }
}
