package com.billsplitter.app.data

import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.PersonPalette
import com.billsplitter.app.model.TipSplitMode
import org.junit.Assert.assertEquals
import org.junit.Test

class SplitCalculatorTest {

    private val me = PersonPalette.defaultFavorites[0]
    private val brian = PersonPalette.defaultFavorites[1]
    private val lexi = PersonPalette.defaultFavorites[2]
    private val denise = PersonPalette.defaultFavorites[3]

    @Test
    fun `defaults to 10 percent tip divided across everyone when no service charge exists`() {
        val items = listOf(
            BillItem(name = "Salmon", priceCents = 2400, assignedPersonIds = setOf(me.id)),
            BillItem(name = "Burger", priceCents = 1600, assignedPersonIds = setOf(brian.id)),
            BillItem(name = "Risotto", priceCents = 2000, assignedPersonIds = setOf(lexi.id)),
            BillItem(name = "Salad", priceCents = 2000, assignedPersonIds = setOf(denise.id))
        )

        val defaultTip = SplitCalculator.defaultTipPercent(hasServiceCharge = false)
        assertEquals(10f, defaultTip)

        val summary = SplitCalculator.calculate(
            items = items,
            activePeople = listOf(me, brian, lexi, denise),
            serviceChargeCents = 0,
            tipPercent = defaultTip,
            tipSplitMode = TipSplitMode.EVEN_ACROSS_EVERYONE
        )

        // $80.00 subtotal -> $8.00 tip divided evenly across 4 people = $2.00 each
        assertEquals(800, summary.additionalTipCents)
        assertEquals(8800, summary.grandTotalCents)

        val byId = summary.personBreakdowns.associateBy { it.person.id }
        assertEquals(2600, byId[me.id]!!.totalOwedCents)
        assertEquals(1800, byId[brian.id]!!.totalOwedCents)
        assertEquals(2200, byId[lexi.id]!!.totalOwedCents)
        assertEquals(2200, byId[denise.id]!!.totalOwedCents)
    }

    @Test
    fun `adds zero extra tip by default when service charge is on the bill`() {
        val items = listOf(
            BillItem(name = "Steak", priceCents = 3000, assignedPersonIds = setOf(me.id)),
            BillItem(name = "Pasta", priceCents = 2000, assignedPersonIds = setOf(brian.id))
        )

        val defaultTip = SplitCalculator.defaultTipPercent(hasServiceCharge = true)
        assertEquals(0f, defaultTip)

        val summary = SplitCalculator.calculate(
            items = items,
            activePeople = listOf(me, brian),
            serviceChargeCents = 600,
            tipPercent = defaultTip,
            tipSplitMode = TipSplitMode.EVEN_ACROSS_EVERYONE
        )

        assertEquals(0, summary.additionalTipCents)
        assertEquals(600, summary.serviceChargeCents)
        assertEquals(5600, summary.grandTotalCents)

        val byId = summary.personBreakdowns.associateBy { it.person.id }
        assertEquals(3300, byId[me.id]!!.totalOwedCents)
        assertEquals(2300, byId[brian.id]!!.totalOwedCents)
    }

    @Test
    fun `splits shared appetizers accurately with zero penny drift`() {
        val items = listOf(
            BillItem(
                name = "Shared Calamari",
                priceCents = 1000,
                assignedPersonIds = setOf(me.id, brian.id, lexi.id)
            )
        )

        val summary = SplitCalculator.calculate(
            items = items,
            activePeople = listOf(me, brian, lexi),
            serviceChargeCents = 0,
            tipPercent = 10f
        )

        // $10.00 + $1.00 tip = $11.00 total -> sum of all people's owed cents must equal 1100 exactly
        val sumOwed = summary.personBreakdowns.sumOf { it.totalOwedCents }
        assertEquals(1100, sumOwed)
    }

    @Test
    fun `tracks unassigned items transparently without silently inflating individual totals`() {
        val items = listOf(
            BillItem(name = "Salmon", priceCents = 2400, assignedPersonIds = setOf(me.id)),
            BillItem(name = "Shared Fries", priceCents = 1000, assignedPersonIds = emptySet())
        )

        val summary = SplitCalculator.calculate(
            items = items,
            activePeople = listOf(me, brian),
            serviceChargeCents = 0,
            tipPercent = 10f,
            tipSplitMode = TipSplitMode.EVEN_ACROSS_EVERYONE
        )

        assertEquals(1, summary.unassignedItems.size)
        assertEquals(1000, summary.unassignedSubtotalCents)
        // Subtotal $34.00 + 10% tip ($3.40) = $37.40 grand total; $10.00 remains unassigned
        assertEquals(3740, summary.grandTotalCents)
        assertEquals(2740, summary.totalAssignedOwedCents)
        assertEquals(summary.grandTotalCents, summary.totalAssignedOwedCents + summary.unassignedSubtotalCents)
    }

    @Test
    fun `splits weighted shared items accurately according to custom share weights`() {
        val items = listOf(
            BillItem(
                name = "Bottle of Pinot",
                priceCents = 6000,
                assignedPersonIds = setOf(me.id, brian.id),
                assigneeWeights = mapOf(me.id to 2, brian.id to 1)
            )
        )

        val summary = SplitCalculator.calculate(
            items = items,
            activePeople = listOf(me, brian),
            serviceChargeCents = 0,
            tipPercent = 0f
        )

        val byId = summary.personBreakdowns.associateBy { it.person.id }
        // 2:1 split of $60.00 -> Me $40.00, Brian $20.00
        assertEquals(4000, byId[me.id]!!.itemsSubtotalCents)
        assertEquals(2000, byId[brian.id]!!.itemsSubtotalCents)
        assertEquals(2, byId[me.id]!!.assignedItems.first().weight)
        assertEquals(3, byId[me.id]!!.assignedItems.first().totalWeight)
    }

    @Test
    fun `prorates bill-level discount across diners and computes tip on net subtotal`() {
        val items = listOf(
            BillItem(name = "Ribeye", priceCents = 6000, assignedPersonIds = setOf(me.id)),
            BillItem(name = "Pasta", priceCents = 2000, assignedPersonIds = setOf(brian.id))
        )

        val summary = SplitCalculator.calculate(
            items = items,
            activePeople = listOf(me, brian),
            discountCents = 2000, // $20 off $80 -> net $60
            serviceChargeCents = 0,
            tipPercent = 10f, // 10% of $60 = $6.00 divided evenly ($3 each)
            tipSplitMode = TipSplitMode.EVEN_ACROSS_EVERYONE
        )

        assertEquals(2000, summary.discountCents)
        assertEquals(600, summary.additionalTipCents)
        assertEquals(6600, summary.grandTotalCents)

        val byId = summary.personBreakdowns.associateBy { it.person.id }
        // Me gets 75% of discount ($15) -> $45 + $3 tip = $48.00
        assertEquals(1500, byId[me.id]!!.discountShareCents)
        assertEquals(4800, byId[me.id]!!.totalOwedCents)
        // Brian gets 25% of discount ($5) -> $15 + $3 tip = $18.00
        assertEquals(500, byId[brian.id]!!.discountShareCents)
        assertEquals(1800, byId[brian.id]!!.totalOwedCents)
    }

    @Test
    fun `reserves proportional adjustments for unassigned items`() {
        val summary = SplitCalculator.calculate(
            items = listOf(
                BillItem(name = "Starter", priceCents = 200, assignedPersonIds = setOf(me.id)),
                BillItem(name = "Main", priceCents = 800)
            ),
            activePeople = listOf(me, brian),
            discountCents = 500,
            taxCents = 100,
            serviceChargeCents = 50,
            tipPercent = 10f,
            tipSplitMode = TipSplitMode.PROPORTIONAL_TO_ITEMS
        )

        val first = summary.personBreakdowns.first()
        assertEquals(100, first.discountShareCents)
        assertEquals(20, first.taxShareCents)
        assertEquals(10, first.serviceChargeShareCents)
        assertEquals(10, first.tipShareCents)
        assertEquals(140, summary.totalAssignedOwedCents)
        assertEquals(560, summary.remainingOwedCents)
        assertEquals(800, summary.unassignedSubtotalCents)
        assertEquals(700, summary.grandTotalCents)
    }

    @Test
    fun `rounds a half cent of tip up`() {
        val summary = SplitCalculator.calculate(
            items = listOf(BillItem(name = "Item", priceCents = 100, assignedPersonIds = setOf(me.id))),
            activePeople = listOf(me),
            tipPercent = 7.5f
        )
        assertEquals(8, summary.additionalTipCents)
        assertEquals(108, summary.totalAssignedOwedCents)
    }

    @Test
    fun `distributes a single cent to the greatest weight even when weights exceed an Int`() {
        assertEquals(
            listOf(0L, 1L),
            SplitCalculator.distributeExtra(1, listOf(Int.MAX_VALUE.toLong() - 1, Int.MAX_VALUE.toLong()), false)
        )
    }

    @Test
    fun `large partial bills reconcile including proportional shares beyond Int range`() {
        val itemPrice = Int.MAX_VALUE
        val items = List(10) { index ->
            BillItem(name = "Item $index", priceCents = itemPrice,
                assignedPersonIds = if (index < 7) setOf(me.id) else emptySet())
        }
        val summary = SplitCalculator.calculate(items, listOf(me, brian), taxCents = itemPrice,
            tipPercent = 30f, tipSplitMode = TipSplitMode.PROPORTIONAL_TO_ITEMS)

        assertEquals(21_474_836_470L, summary.billItemsSubtotalCents)
        assertEquals(6_442_450_941L, summary.additionalTipCents)
        assertEquals(30_064_771_058L, summary.grandTotalCents)
        assertEquals(21_045_339_741L, summary.totalAssignedOwedCents)
        assertEquals(9_019_431_317L, summary.remainingOwedCents)
        assertEquals(
            listOf("Assigned Total" to 21_045_339_741L, "Remaining to Assign" to 9_019_431_317L,
                "Grand Total" to 30_064_771_058L),
            summary.exportTotals().takeLast(3)
        )
    }
}
