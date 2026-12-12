package com.billsplitter.app.data

import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.PersonPalette
import com.billsplitter.app.model.SavedBillRecord
import com.billsplitter.app.ui.BillUiState
import com.billsplitter.app.ui.updatePayerFor
import org.junit.Assert.assertEquals
import org.junit.Test

class BillInsightsTest {
    private val people = PersonPalette.defaultFavorites.take(4)

    @Test
    fun `marks are kept for the same payer but not applied to a replacement payer`() {
        val (me, brian, lexi) = people
        val state = BillUiState(
            activePersonIds = listOf(me.id, brian.id, lexi.id),
            payerPersonId = me.id,
            paidPersonIds = setOf(brian.id)
        )
        val summary = SplitCalculator.calculate(
            listOf(BillItem(name = "Lunch", priceCents = 700, assignedPersonIds = setOf(brian.id))),
            state.activePeople,
            tipPercent = 0f
        )
        assertEquals(Settlement(700L, 0L, 1, 1),
            summary.settlement(me.id, state.updatePayerFor(state).paidPersonIds))
        val changed = state.updatePayerFor(state.copy(payerPersonId = lexi.id))
        assertEquals(Settlement(0L, 700L, 0, 1), summary.settlement(lexi.id, changed.paidPersonIds))
        val removed = state.updatePayerFor(state.copy(activePersonIds = listOf(lexi.id, brian.id)))
        assertEquals(lexi.id, removed.payerPersonId)
        assertEquals(emptySet<String>(), removed.paidPersonIds)
    }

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
