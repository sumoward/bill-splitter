package com.billsplitter.app.data

import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.PersonPalette
import com.billsplitter.app.model.SavedBillRecord
import org.junit.Assert.assertEquals
import org.junit.Test

class BillInsightsTest {
    private val people = PersonPalette.defaultFavorites.take(4)

    @Test
    fun `search matches all terms across title diner and item without changing history order`() {
        val bills = listOf(
            SavedBillRecord(title = "Friday Dinner", grandTotalCents = 750,
                activePeople = listOf(people[1]), items = listOf(BillItem(name = "Pasta", priceCents = 750))),
            SavedBillRecord(title = "Friday Dinner", grandTotalCents = 500,
                activePeople = listOf(people[2]), items = listOf(BillItem(name = "Toast", priceCents = 500)))
        )
        assertEquals(listOf(bills.first()), bills.searchBills("  FRIDAY   brian pasta "))
        assertEquals(emptyList<SavedBillRecord>(), bills.searchBills("pasta lexi"))
        assertEquals(bills, bills.searchBills("Friday"))
        assertEquals(bills, bills.searchBills(" "))
    }

    @Test
    fun `settlement excludes payer unassigned items and diners owing nothing`() {
        val items = listOf(
            BillItem(name = "Starter", priceCents = 1300, assignedPersonIds = setOf(people[1].id)),
            BillItem(name = "Lunch", priceCents = 700, assignedPersonIds = setOf(people[2].id)),
            BillItem(name = "Unassigned", priceCents = 1500)
        )
        val summary = SplitCalculator.calculate(items, people, tipPercent = 0f)
        assertEquals(Settlement(1300L, 700L, 1, 2),
            summary.settlement(people.first().id, setOf(people[1].id)))
    }
}
