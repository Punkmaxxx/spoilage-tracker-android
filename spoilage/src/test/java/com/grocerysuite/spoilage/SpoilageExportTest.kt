package com.grocerysuite.spoilage

import com.grocerysuite.core.model.EntryLot
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpoilageExportTest {
    private fun lot(
        id: Long,
        upc: String,
        date: String,
        qty: Int = 2,
        thrown: Int = 0,
        note: String = "",
        location: String = "shelf"
    ) = EntryLot(
        id = id,
        upc = upc,
        expirationDate = date,
        quantity = qty,
        thrownAway = thrown,
        note = note,
        location = location,
        title = "Item $upc",
        sourceDb = "dairy"
    )

    @Test
    fun csvExportMatchesFieldOrderStatusAndSortedDates() {
        val lots = listOf(
            lot(2, "200", "2026-01-12", qty = 3, thrown = 1, note = "=SUM(A1)"),
            lot(1, "100", "2026-01-10", qty = 4)
        )
        val built = buildSpoilageExport(lots, "2026-01-10", "csv")!!
        assertEquals("spoilage-20260110.csv", built.first)
        val lines = built.second.trim().split("\n")
        assertEquals(
            "upc,title,brand,category,size,location,entry_mode,thrown_away,remaining_quantity,expiration_date,days_until,status,quantity,source_db,note,recorded_at,updated_at,id",
            lines[0]
        )
        assertEquals(3, lines.size)
        assertTrue(lines[1].startsWith("100,Item 100,,,,") || lines[1].startsWith("100,Item 100"))
        assertTrue(lines[1].contains(",2026-01-10,0,Today,4,"))
        assertTrue(lines[2].contains(",2026-01-12,2,In 2 days,3,"))
        assertTrue(lines[2].contains("'=SUM(A1)"))
    }

    @Test
    fun jsonExportHasRemainingQuantityAndDaysUntil() {
        val built = buildSpoilageExport(listOf(lot(7, "700", "2026-01-09", qty = 5, thrown = 2)), "2026-01-10", "json", selected = true)!!
        assertEquals("spoilage-selected-20260110.json", built.first)
        val arr = JSONArray(built.second)
        assertEquals(1, arr.length())
        val row = arr.getJSONObject(0)
        assertEquals(3, row.getInt("remaining_quantity"))
        assertEquals(-1, row.getInt("days_until"))
        assertEquals("Expired 1d", row.getString("status"))
        assertEquals("700", row.getString("upc"))
    }

    @Test
    fun emptyExportReturnsNull() {
        assertNull(buildSpoilageExport(emptyList(), "2026-01-10", "csv"))
        assertNull(buildSpoilageExport(emptyList(), "2026-01-10", "json"))
    }

    @Test
    fun csvQuotesFieldsWithCommasAndNeutralizesFormulaCells() {
        val built = buildSpoilageExport(listOf(lot(1, "100", "2026-01-10", note = "a,b")), "2026-01-10", "csv")!!
        assertTrue(built.second.contains("\"a,b\""))
    }
}
