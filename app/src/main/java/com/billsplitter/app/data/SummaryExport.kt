package com.billsplitter.app.data

import com.billsplitter.app.model.SplitSummary

internal fun SplitSummary.exportTotals(): List<Pair<String, Long>> = buildList {
    add("Items Subtotal" to billItemsSubtotalCents)
    if (discountCents > 0) add("Discount" to -discountCents.toLong())
    if (taxCents > 0) add("Tax" to taxCents.toLong())
    if (serviceChargeCents > 0) add("Service Charge" to serviceChargeCents.toLong())
    if (additionalTipCents > 0) add("Tip" to additionalTipCents)
    if (unassignedItems.isNotEmpty()) {
        add("Assigned Total" to totalAssignedOwedCents)
        add("Remaining to Assign" to remainingOwedCents)
    }
    add("Grand Total" to grandTotalCents)
}
