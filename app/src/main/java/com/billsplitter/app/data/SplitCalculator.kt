package com.billsplitter.app.data

import com.billsplitter.app.model.AssignedItemShare
import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.Person
import com.billsplitter.app.model.PersonBreakdown
import com.billsplitter.app.model.SplitSummary
import com.billsplitter.app.model.TipSplitMode
import java.math.RoundingMode

/**
 * Computes penny-accurate per-person bill splits, enforcing the default tip rules:
 * - If a service charge is already present on the bill -> 0% additional tip by default.
 * - If no service charge is present -> 10% tip divided across everyone by default.
 */
object SplitCalculator {

    const val DEFAULT_TIP_WITHOUT_SERVICE_CHARGE = 10f
    const val DEFAULT_TIP_WITH_SERVICE_CHARGE = 0f
    const val MAX_TIP_PERCENT = 30f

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
        val indexByPerson = activePeople.withIndex().associate { (index, person) -> person.id to index }
        val assigned = List(activePeople.size) { mutableListOf<AssignedItemShare>() }
        val subtotals = LongArray(activePeople.size)
        val unassignedItems = mutableListOf<BillItem>()
        var billItemsSubtotalCents = 0L
        var unassignedSubtotal = 0L

        for (item in items) {
            val price = item.priceCents.coerceAtLeast(0)
            billItemsSubtotalCents += price
            val validAssignees = item.assignedPersonIds.mapNotNull(indexByPerson::get).sorted()
            if (validAssignees.isEmpty()) {
                unassignedItems.add(item)
                unassignedSubtotal += price
            } else {
                val weights = validAssignees.map { item.weightFor(activePeople[it].id) }
                val totalWeight = weights.sum().coerceAtLeast(1)
                val shares = if (validAssignees.size == 1) null else {
                    distributeExtra(price.toLong(), weights.map(Int::toLong), evenOnly = false)
                }
                validAssignees.forEachIndexed { idx, personIndex ->
                    val share = shares?.get(idx)?.toInt() ?: price
                    subtotals[personIndex] += share.toLong()
                    assigned[personIndex].add(
                        AssignedItemShare(
                            item = item,
                            shareCents = share,
                            splitCount = validAssignees.size,
                            weight = weights[idx],
                            totalWeight = totalWeight
                        )
                    )
                }
            }
        }

        val effectiveDiscount = discountCents.toLong().coerceIn(0L, billItemsSubtotalCents)
        val perPersonItemSubtotals = subtotals.toList()
        val proportionalWeights = if (unassignedSubtotal > 0) {
            perPersonItemSubtotals + unassignedSubtotal
        } else {
            perPersonItemSubtotals
        }

        val discountShares = distributeExtra(
            totalExtraCents = effectiveDiscount,
            weights = proportionalWeights,
            evenOnly = false
        )

        val netBillSubtotal = (billItemsSubtotalCents - effectiveDiscount).coerceAtLeast(0)
        val effectiveTipPercent = tipPercent.takeIf { it.isFinite() }?.coerceIn(0f, MAX_TIP_PERCENT) ?: 0f
        val additionalTipCents = netBillSubtotal.toBigDecimal()
            .multiply(effectiveTipPercent.toBigDecimal())
            .movePointLeft(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()

        val taxShares = distributeExtra(
            totalExtraCents = taxCents.coerceAtLeast(0).toLong(),
            weights = proportionalWeights,
            evenOnly = false
        )

        val evenTipAndService = tipSplitMode == TipSplitMode.EVEN_ACROSS_EVERYONE
        val tipAndServiceWeights = if (evenTipAndService) perPersonItemSubtotals else proportionalWeights
        val serviceShares = distributeExtra(
            totalExtraCents = serviceChargeCents.coerceAtLeast(0).toLong(),
            weights = tipAndServiceWeights,
            evenOnly = evenTipAndService
        )

        val tipShares = distributeExtra(
            totalExtraCents = additionalTipCents,
            weights = tipAndServiceWeights,
            evenOnly = evenTipAndService
        )

        val breakdowns = activePeople.mapIndexed { idx, person ->
            val itemsTotal = perPersonItemSubtotals[idx]
            val discShare = discountShares[idx]
            val taxShare = taxShares[idx]
            val svcShare = serviceShares[idx]
            val tipShare = tipShares[idx]
            PersonBreakdown(
                person = person,
                assignedItems = assigned[idx],
                itemsSubtotalCents = itemsTotal,
                discountShareCents = discShare.toInt(),
                taxShareCents = taxShare.toInt(),
                serviceChargeShareCents = svcShare.toInt(),
                tipShareCents = tipShare,
                totalOwedCents = (itemsTotal - discShare + taxShare + svcShare + tipShare).coerceAtLeast(0)
            )
        }

        val grandTotal = netBillSubtotal + taxCents.coerceAtLeast(0) +
            serviceChargeCents.coerceAtLeast(0) + additionalTipCents

        return SplitSummary(
            personBreakdowns = breakdowns,
            unassignedItems = unassignedItems,
            unassignedSubtotalCents = unassignedSubtotal,
            billItemsSubtotalCents = billItemsSubtotalCents,
            discountCents = effectiveDiscount.toInt(),
            taxCents = taxCents.coerceAtLeast(0),
            serviceChargeCents = serviceChargeCents.coerceAtLeast(0),
            additionalTipCents = additionalTipCents,
            tipPercent = effectiveTipPercent,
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
        totalExtraCents: Long,
        weights: List<Long>,
        evenOnly: Boolean
    ): List<Long> {
        val count = weights.size
        if (count == 0) return emptyList()
        if (totalExtraCents <= 0) return List(count) { 0L }
        if (count == 1) return listOf(totalExtraCents)

        val weightSum = weights.sum()
        if (evenOnly || weightSum <= 0) {
            val base = totalExtraCents / count
            val remainder = totalExtraCents % count
            return List(count) { base + if (it < remainder) 1 else 0 }
        }

        val fractions = LongArray(count)
        val floors = weights.mapIndexed { index, weight ->
            if (weight <= Long.MAX_VALUE / totalExtraCents) {
                val numerator = totalExtraCents * weight
                fractions[index] = numerator % weightSum
                numerator / weightSum
            } else {
                val (floor, fraction) = totalExtraCents.toBigInteger().multiply(weight.toBigInteger())
                    .divideAndRemainder(weightSum.toBigInteger())
                fractions[index] = fraction.toLong()
                floor.toLong()
            }
        }.toMutableList()
        val remainder = (totalExtraCents - floors.sum()).toInt()

        val orderByFraction = fractions.indices.sortedByDescending { fractions[it] }
        for (index in orderByFraction.take(remainder)) {
            floors[index] += 1
        }
        return floors
    }
}
