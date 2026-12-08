package com.billsplitter.app.model

import java.util.UUID

data class Person(
    val id: String,
    val name: String,
    val colorHex: Long,
    val isFavorite: Boolean = true
)

data class BillItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val priceCents: Int,
    val quantity: Int = 1,
    val assignedPersonIds: Set<String> = emptySet(),
    val rawLine: String = "",
    val normalizedTop: Float? = null,
    val normalizedBottom: Float? = null
)

enum class GroupMode {
    TWO_PERSON,
    MULTI_PERSON
}

enum class TipSplitMode {
    EVEN_ACROSS_EVERYONE,
    PROPORTIONAL_TO_ITEMS
}

data class OcrLineBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class ParsedReceipt(
    val items: List<BillItem>,
    val detectedServiceChargeCents: Int? = null,
    val detectedServiceChargePercent: Double? = null,
    val detectedTaxCents: Int? = null,
    val detectedSubtotalCents: Int? = null,
    val detectedTotalCents: Int? = null,
    val rawText: String = ""
) {
    val hasServiceCharge: Boolean
        get() = (detectedServiceChargeCents ?: 0) > 0
}

data class AssignedItemShare(
    val item: BillItem,
    val shareCents: Int,
    val splitCount: Int
)

data class PersonBreakdown(
    val person: Person,
    val assignedItems: List<AssignedItemShare>,
    val itemsSubtotalCents: Int,
    val taxShareCents: Int,
    val serviceChargeShareCents: Int,
    val tipShareCents: Int,
    val totalOwedCents: Int
)

data class SplitSummary(
    val personBreakdowns: List<PersonBreakdown>,
    val unassignedItems: List<BillItem>,
    val unassignedSubtotalCents: Int,
    val billItemsSubtotalCents: Int,
    val taxCents: Int,
    val serviceChargeCents: Int,
    val additionalTipCents: Int,
    val tipPercent: Float,
    val grandTotalCents: Int
) {
    val totalAssignedOwedCents: Int
        get() = personBreakdowns.sumOf { it.totalOwedCents }
}

object PersonPalette {
    val colors = listOf(
        0xFF0F766EL, // Deep Teal (Me)
        0xFF4F46E5L, // Indigo (Brian)
        0xFF059669L, // Emerald (Lexi)
        0xFF9333EAL, // Royal Violet (Denise)
        0xFF0284C7L, // Sky Blue (Sam)
        0xFFDB2777L, // Berry Pink (Jordan)
        0xFF475569L, // Cool Slate
        0xFF0891B2L  // Cyan
    )

    val defaultFavorites = listOf(
        Person(id = "me", name = "Me", colorHex = colors[0], isFavorite = true),
        Person(id = "brian", name = "Brian", colorHex = colors[1], isFavorite = true),
        Person(id = "lexi", name = "Lexi", colorHex = colors[2], isFavorite = true),
        Person(id = "denise", name = "Denise", colorHex = colors[3], isFavorite = true),
        Person(id = "sam", name = "Sam", colorHex = colors[4], isFavorite = true),
        Person(id = "jordan", name = "Jordan", colorHex = colors[5], isFavorite = true)
    )
}

object CurrencyFormat {
    fun formatCents(cents: Int, symbol: String = "$"): String {
        val negative = cents < 0
        val absCents = kotlin.math.abs(cents)
        val dollars = absCents / 100
        val rem = absCents % 100
        val prefix = if (negative) "-$symbol" else symbol
        return "$prefix$dollars.${rem.toString().padStart(2, '0')}"
    }
}

object SampleReceipts {
    /** Sample dinner bill with NO service charge -> app defaults to 10% tip divided across everyone. */
    val casualDinnerRaw = """
        HARBOR BISTRO & GRILL
        Table 14 - 4 Guests
        Margherita Flatbread          14.50
        Crispy Calamari               13.00
        Grilled Salmon                24.00
        Mushroom Risotto              19.50
        Smash Burger & Fries          16.50
        Caesar Salad                  12.00
        Craft IPA                      7.50
        House Pinot Grigio             9.50
        Sparkling Water                4.50
        Tiramisu                       8.50
        Subtotal                     129.50
        Total                        129.50
    """.trimIndent()

    /** Sample bill WITH a 12.5% service charge -> app detects it and adds 0% extra tip. */
    val withServiceChargeRaw = """
        THE COPPER KITCHEN
        Table 8 - Group
        Truffle Fries                  8.50
        Steak Frites                  29.00
        Roasted Chicken               21.50
        Prawn Linguine                22.00
        2x Negroni                    24.00
        House Lemonade                 5.00
        Subtotal                     110.00
        Service Charge (12.5%)        13.75
        Total                        123.75
    """.trimIndent()
}
