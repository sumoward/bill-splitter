package com.billsplitter.app.data

import com.billsplitter.app.model.AssignedItemShare
import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.Person
import com.billsplitter.app.model.PersonBreakdown
import com.billsplitter.app.model.SplitSummary
import com.billsplitter.app.model.TipSplitMode
import kotlin.math.roundToInt

/**
 * Computes penny-accurate per-person bill splits, enforcing the default tip rules:
 * - If a service charge is already present on the bill -> 0% additional tip by default.
 * - If no service charge is present -> 10% tip divided across everyone by default.
 */
object SplitCalculator {

    const val DEFAULT_TIP_WITHOUT_SERVICE_CHARGE = 10f
    const val DEFAULT_TIP_WITH_SERVICE_CHARGE = 0f

    fun defaultTipPercent(hasServiceCharge: Boolean): Float =
        if (hasServiceCharge) DEFAULT_TIP_WITH_SERVICE_CHARGE else DEFAULT_TIP_WITHOUT_SERVICE_CHARGE

    fun calculate(
        items: List<BillItem>,
        activePeople: List<Person>,
        taxCents: Int = 0,
        discountCents: Int = 0,
        serviceChargeCents: Int = 0,
        tipPercent: Float = defaultTipPercent(serviceChargeCents > 0),
        tipSplitMode: TipSplitMode = TipSplitMode.EVEN_ACROSS_EVERYONE
    ): SplitSummary {
        val activeIds = activePeople.map { it.id }.toSet()
        val billItemsSubtotalCents = items.sumOf { it.priceCents }
        val effectiveDiscount = discountCents.coerceIn(0, billItemsSubtotalCents)

        val assignedMap = activePeople.associate { it.id to mutableListOf<AssignedItemShare>() }
        val unassignedItems = mutableListOf<BillItem>()

        for (item in items) {
            val validAssignees = activePeople.filter { it.id in item.assignedPersonIds && it.id in activeIds }
            if (validAssignees.isEmpty()) {
                unassignedItems.add(item)
            } else {
                val weights = validAssignees.map { item.weightFor(it.id) }
                val totalWeight = weights.sum().coerceAtLeast(1)
                val shares = distributeExtra(
                    totalExtraCents = item.priceCents,
                    weights = weights,
                    evenOnly = false
                )
                validAssignees.forEachIndexed { idx, person ->
                    assignedMap[person.id]?.add(
                        AssignedItemShare(
                            item = item,
                            shareCents = shares[idx],
                            splitCount = validAssignees.size,
                            weight = weights[idx],
                            totalWeight = totalWeight
                        )
                    )
                }
            }
        }

        val perPersonItemSubtotals = activePeople.map { person ->
            assignedMap[person.id]?.sumOf { it.shareCents } ?: 0
        }

        val discountShares = distributeExtra(
            totalExtraCents = effectiveDiscount,
            weights = perPersonItemSubtotals,
            evenOnly = false
        )

        val netBillSubtotal = (billItemsSubtotalCents - effectiveDiscount).coerceAtLeast(0)
        val additionalTipCents = ((netBillSubtotal * tipPercent) / 100.0).roundToInt().coerceAtLeast(0)

        val taxShares = distributeExtra(
            totalExtraCents = taxCents.coerceAtLeast(0),
            weights = perPersonItemSubtotals,
            evenOnly = false
        )

        val evenTipAndService = tipSplitMode == TipSplitMode.EVEN_ACROSS_EVERYONE
        val serviceShares = distributeExtra(
            totalExtraCents = serviceChargeCents.coerceAtLeast(0),
            weights = perPersonItemSubtotals,
            evenOnly = evenTipAndService
        )

        val tipShares = distributeExtra(
            totalExtraCents = additionalTipCents,
            weights = perPersonItemSubtotals,
            evenOnly = evenTipAndService
        )

        val breakdowns = activePeople.mapIndexed { idx, person ->
            val itemsTotal = perPersonItemSubtotals[idx]
            val discShare = discountShares.getOrElse(idx) { 0 }
            val taxShare = taxShares.getOrElse(idx) { 0 }
            val svcShare = serviceShares.getOrElse(idx) { 0 }
            val tipShare = tipShares.getOrElse(idx) { 0 }
            PersonBreakdown(
                person = person,
                assignedItems = assignedMap[person.id].orEmpty(),
                itemsSubtotalCents = itemsTotal,
                discountShareCents = discShare,
                taxShareCents = taxShare,
                serviceChargeShareCents = svcShare,
                tipShareCents = tipShare,
                totalOwedCents = (itemsTotal - discShare + taxShare + svcShare + tipShare).coerceAtLeast(0)
            )
        }

        val unassignedSubtotal = unassignedItems.sumOf { it.priceCents }
        val grandTotal = netBillSubtotal + taxCents.coerceAtLeast(0) +
            serviceChargeCents.coerceAtLeast(0) + additionalTipCents

        return SplitSummary(
            personBreakdowns = breakdowns,
            unassignedItems = unassignedItems,
            unassignedSubtotalCents = unassignedSubtotal,
            billItemsSubtotalCents = billItemsSubtotalCents,
            discountCents = effectiveDiscount,
            taxCents = taxCents.coerceAtLeast(0),
            serviceChargeCents = serviceChargeCents.coerceAtLeast(0),
            additionalTipCents = additionalTipCents,
            tipPercent = tipPercent,
            grandTotalCents = grandTotal
        )
    }

    /**
     * Splits [totalCents] across [count] people with penny accuracy so the shares sum exactly to [totalCents].
     */
    fun splitEvenlyCents(totalCents: Int, count: Int): List<Int> {
        if (count <= 0) return emptyList()
        val base = totalCents / count
        val remainder = totalCents % count
        return List(count) { idx -> base + if (idx < remainder) 1 else 0 }
    }

    /**
     * Distributes [totalExtraCents] either evenly across everyone or proportionally to [weights].
     * Uses largest-remainder rounding so the shares always sum to exactly [totalExtraCents].
     */
    internal fun distributeExtra(
        totalExtraCents: Int,
        weights: List<Int>,
        evenOnly: Boolean
    ): List<Int> {
        val count = weights.size
        if (count == 0) return emptyList()
        if (totalExtraCents <= 0) return List(count) { 0 }

        val weightSum = weights.sum()
        if (evenOnly || weightSum <= 0) {
            return splitEvenlyCents(totalExtraCents, count)
        }

        val exactShares = weights.map { (totalExtraCents.toDouble() * it) / weightSum.toDouble() }
        val floors = exactShares.map { kotlin.math.floor(it).toInt() }.toMutableList()
        var remainder = totalExtraCents - floors.sum()

        val orderByFraction = exactShares.indices.sortedByDescending { exactShares[it] - floors[it] }
        for (i in 0 until remainder) {
            floors[orderByFraction[i % count]] += 1
        }
        return floors
    }
}
