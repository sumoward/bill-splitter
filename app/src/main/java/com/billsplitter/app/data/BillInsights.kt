package com.billsplitter.app.data

import com.billsplitter.app.model.SavedBillRecord
import com.billsplitter.app.model.SplitSummary

internal fun List<SavedBillRecord>.searchBills(query: String): List<SavedBillRecord> {
    val terms = query.trim().split(Regex("\\s+")).filter(String::isNotEmpty)
    if (terms.isEmpty()) return this
    return filter { bill ->
        terms.all { term ->
            bill.title.contains(term, ignoreCase = true) ||
                bill.activePeople.any { it.name.contains(term, ignoreCase = true) } ||
                bill.items.any { it.name.contains(term, ignoreCase = true) }
        }
    }
}

internal data class Settlement(
    val paidCents: Long,
    val outstandingCents: Long,
    val paidCount: Int,
    val owingCount: Int
)

internal fun SplitSummary.settlement(payerId: String, paidIds: Set<String>): Settlement {
    var paid = 0L
    var outstanding = 0L
    var paidCount = 0
    var owingCount = 0
    val effectivePayer = personBreakdowns.firstOrNull { it.person.id == payerId }
        ?: personBreakdowns.firstOrNull()
    for (row in personBreakdowns) {
        if (row === effectivePayer || row.totalOwedCents <= 0) continue
        owingCount++
        if (row.person.id in paidIds) {
            paid += row.totalOwedCents
            paidCount++
        } else {
            outstanding += row.totalOwedCents
        }
    }
    return Settlement(paid, outstanding, paidCount, owingCount)
}
