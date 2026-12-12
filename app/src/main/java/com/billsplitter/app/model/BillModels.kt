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
    val assigneeWeights: Map<String, Int> = emptyMap(),
    val rawLine: String = "",
    val normalizedTop: Float? = null,
    val normalizedBottom: Float? = null
) {
    fun weightFor(personId: String): Int = (assigneeWeights[personId] ?: 1).coerceIn(1, 10)
    fun hasCustomWeights(): Boolean = assignedPersonIds.any { weightFor(it) != 1 }
}

enum class GroupMode {
    TWO_PERSON,
    MULTI_PERSON
}

enum class TipSplitMode {
    EVEN_ACROSS_EVERYONE,
    PROPORTIONAL_TO_ITEMS
}

enum class ThemeMode(val label: String) {
    SYSTEM("Auto"),
    LIGHT("Light"),
    DARK("Dark")
}

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val label: String
)

object SupportedCurrencies {
    val all = listOf(
        CurrencyOption("USD", "$", "USD ($)"),
        CurrencyOption("GBP", "£", "GBP (£)"),
        CurrencyOption("EUR", "€", "EUR (€)"),
        CurrencyOption("CAD", "CA$", "CAD (CA$)"),
        CurrencyOption("AUD", "A$", "AUD (A$)"),
        CurrencyOption("JPY", "¥", "JPY (¥)")
    )
}

data class PaymentInfo(
    val venmoHandle: String = "",
    val paypalHandle: String = "",
    val cashAppHandle: String = "",
    val bankNote: String = ""
) {
    val hasAny: Boolean
        get() = venmoHandle.isNotBlank() || paypalHandle.isNotBlank() ||
            cashAppHandle.isNotBlank() || bankNote.isNotBlank()
}

data class SavedBillRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val savedAtMillis: Long = System.currentTimeMillis(),
    val currencySymbol: String = "$",
    val grandTotalCents: Long,
    val items: List<BillItem>,
    val activePeople: List<Person>,
    val taxCents: Int = 0,
    val discountCents: Int = 0,
    val serviceChargeCents: Int = 0,
    val tipPercent: Float = 10f,
    val tipSplitMode: TipSplitMode = TipSplitMode.EVEN_ACROSS_EVERYONE,
    val payerPersonId: String = "me",
    val paidPersonIds: Set<String> = emptySet()
)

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
    val detectedDiscountCents: Int? = null,
    val detectedSubtotalCents: Int? = null,
    val detectedTotalCents: Int? = null,
    val detectedCurrencySymbol: String? = null,
    val detectedMerchantName: String? = null,
    val rawText: String = ""
) {
    val hasServiceCharge: Boolean
        get() = (detectedServiceChargeCents ?: 0) > 0
}

data class AssignedItemShare(
    val item: BillItem,
    val shareCents: Int,
    val splitCount: Int,
    val weight: Int = 1,
    val totalWeight: Int = splitCount
)

data class PersonBreakdown(
    val person: Person,
    val assignedItems: List<AssignedItemShare>,
    val itemsSubtotalCents: Long,
    val discountShareCents: Int = 0,
    val taxShareCents: Int,
    val serviceChargeShareCents: Int,
    val tipShareCents: Long,
    val totalOwedCents: Long
)

data class SplitSummary(
    val personBreakdowns: List<PersonBreakdown>,
    val unassignedItems: List<BillItem>,
    val unassignedSubtotalCents: Long,
    val billItemsSubtotalCents: Long,
    val discountCents: Int = 0,
    val taxCents: Int,
    val serviceChargeCents: Int,
    val additionalTipCents: Long,
    val tipPercent: Float,
    val grandTotalCents: Long
) {
    val totalAssignedOwedCents: Long
        get() = personBreakdowns.sumOf { it.totalOwedCents }
    val remainingOwedCents: Long
        get() = grandTotalCents - totalAssignedOwedCents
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
    private val decimalAmount = Regex("""(?:[0-9]+(?:[.,][0-9]*)?|[.,][0-9]+)""")

    fun parseCents(text: String): Int? {
        val amount = text.trim()
        if (!decimalAmount.matches(amount)) return null
        return runCatching {
            amount.replace(',', '.').toBigDecimal().movePointRight(2)
                .setScale(0, java.math.RoundingMode.HALF_UP).intValueExact()
        }.getOrNull()
    }

    fun decimalCents(cents: Int): String = decimalCents(cents.toLong())

    fun decimalCents(cents: Long): String = cents.toBigDecimal().movePointLeft(2).toPlainString()

    fun formatCents(cents: Int, symbol: String = "$"): String = formatCents(cents.toLong(), symbol)

    fun formatCents(cents: Long, symbol: String = "$"): String {
        val units = kotlin.math.abs(cents / 100)
        val rem = kotlin.math.abs(cents % 100)
        val prefix = if (cents < 0) "-$symbol" else symbol
        return "$prefix$units.${rem.toString().padStart(2, '0')}"
    }
}

data class SampleBill(
    val id: String,
    val title: String,
    val subtitle: String,
    val rawText: String,
    val suggestedGroupMode: GroupMode
)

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

    /** Quick 2-person cafe brunch with sales tax and no service charge. */
    val brunchTwoRaw = """
        SUNRISE ROASTERS CAFE
        Table 3 - 2 Guests
        2x Oat Flat White             11.00
        Smashed Avocado Toast         14.50
        Baked Shakshuka               16.00
        Almond Croissant               5.50
        Fresh Orange Juice             6.00
        Subtotal                      53.00
        Sales Tax                      4.24
        Total                         57.24
    """.trimIndent()

    /** Great 3-way split scenario with shared sushi rolls, drinks, and sales tax. */
    val sushiNightRaw = """
        KOI SUSHI & RAMEN
        Table 6 - 3 Guests
        Steamed Edamame                6.50
        2x Miso Soup                   8.00
        Spicy Tuna Roll               14.00
        Dragon Roll                   17.50
        Tonkotsu Ramen                18.00
        Salmon Sashimi                19.50
        3x Asahi Draft                21.00
        Matcha Cheesecake              9.50
        Subtotal                     114.00
        Sales Tax                      9.69
        Total                        123.69
    """.trimIndent()

    /** Large group tapas night with sales tax AND 18% auto-gratuity. */
    val tapasGroupRaw = """
        CASA SOL TAPAS BAR
        Party of 5 - Patio
        Patatas Bravas                 9.50
        Gambas al Ajillo              16.00
        Jamon Iberico                 22.00
        Padron Peppers                 8.50
        2x Sangria Pitcher            52.00
        Espresso Martini              14.00
        Churros con Chocolate         10.00
        Sparkling Water                5.00
        Subtotal                     137.00
        Sales Tax                     10.96
        Auto-Gratuity (18%)           24.66
        Total                        172.62
    """.trimIndent()

    /** Casual pizza & pub night ideal for shared pies and pitchers. */
    val pizzaPubRaw = """
        SLICE HOUSE & TAPROOM
        Booth 11 - Friends
        Hot Honey Pepperoni Pie       24.00
        White Truffle Mushroom Pie    26.00
        Garlic Knots                   8.50
        Buffalo Wings                 15.50
        Caesar Salad                  12.00
        Craft Lager Pitcher           22.00
        Root Beer Float                7.00
        Subtotal                     115.00
        Total                        115.00
    """.trimIndent()

    val all: List<SampleBill> = listOf(
        SampleBill(
            id = "casual_dinner",
            title = "Harbor Bistro Dinner",
            subtitle = "10 items · No service charge (10% tip)",
            rawText = casualDinnerRaw,
            suggestedGroupMode = GroupMode.MULTI_PERSON
        ),
        SampleBill(
            id = "service_charge",
            title = "Copper Kitchen (12.5% Service)",
            subtitle = "6 items · Service included (0% extra tip)",
            rawText = withServiceChargeRaw,
            suggestedGroupMode = GroupMode.MULTI_PERSON
        ),
        SampleBill(
            id = "brunch_two",
            title = "Sunrise Coffee & Brunch",
            subtitle = "5 items · 2-person cafe + sales tax",
            rawText = brunchTwoRaw,
            suggestedGroupMode = GroupMode.TWO_PERSON
        ),
        SampleBill(
            id = "sushi_three",
            title = "Koi Sushi & Ramen Night",
            subtitle = "8 items · Great for 3-way shared rolls + tax",
            rawText = sushiNightRaw,
            suggestedGroupMode = GroupMode.MULTI_PERSON
        ),
        SampleBill(
            id = "tapas_group",
            title = "Casa Sol Tapas (18% Gratuity)",
            subtitle = "8 items · Group share + tax + 18% gratuity",
            rawText = tapasGroupRaw,
            suggestedGroupMode = GroupMode.MULTI_PERSON
        ),
        SampleBill(
            id = "pizza_pub",
            title = "Slice House Pizza & Pub",
            subtitle = "7 items · Shared pies & pitchers (10% tip)",
            rawText = pizzaPubRaw,
            suggestedGroupMode = GroupMode.MULTI_PERSON
        )
    )
}
