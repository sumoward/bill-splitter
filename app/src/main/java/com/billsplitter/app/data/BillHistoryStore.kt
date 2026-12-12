package com.billsplitter.app.data

import android.content.Context
import com.billsplitter.app.model.BillItem
import com.billsplitter.app.model.Person
import com.billsplitter.app.model.PersonPalette
import com.billsplitter.app.model.SavedBillRecord
import com.billsplitter.app.model.TipSplitMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Local JSON-backed history store for saved bills (up to 30 most recent splits).
 */
class BillHistoryStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadHistory(): List<SavedBillRecord> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    parseRecord(array.getJSONObject(i))?.let { add(it) }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveRecord(record: SavedBillRecord): List<SavedBillRecord> {
        val current = loadHistory().filterNot { it.id == record.id }
        val updated = (listOf(record) + current).take(MAX_HISTORY)
        persist(updated)
        return updated
    }

    fun deleteRecord(recordId: String): List<SavedBillRecord> {
        val updated = loadHistory().filterNot { it.id == recordId }
        persist(updated)
        return updated
    }

    private fun persist(records: List<SavedBillRecord>) {
        val array = JSONArray()
        records.forEach { array.put(encodeRecord(it)) }
        prefs.edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    private fun encodeRecord(r: SavedBillRecord): JSONObject = JSONObject().apply {
        put("id", r.id)
        put("title", r.title)
        put("savedAtMillis", r.savedAtMillis)
        put("currencySymbol", r.currencySymbol)
        put("grandTotalCents", r.grandTotalCents)
        put("taxCents", r.taxCents)
        put("discountCents", r.discountCents)
        put("serviceChargeCents", r.serviceChargeCents)
        put("tipPercent", r.tipPercent.toDouble())
        put("tipSplitMode", r.tipSplitMode.name)
        put("payerPersonId", r.payerPersonId)
        put("paidPersonIds", JSONArray(r.paidPersonIds.toList()))
        put("activePeople", JSONArray().apply {
            r.activePeople.forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("colorHex", p.colorHex)
                })
            }
        })
        put("items", JSONArray().apply {
            r.items.forEach { item ->
                put(JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("priceCents", item.priceCents)
                    put("quantity", item.quantity)
                    put("assignedPersonIds", JSONArray(item.assignedPersonIds.toList()))
                    put("assigneeWeights", JSONObject().apply {
                        item.assigneeWeights.forEach { (k, v) -> put(k, v) }
                    })
                })
            }
        })
    }

    private fun parseRecord(obj: JSONObject): SavedBillRecord? = runCatching {
        val paidIds = mutableSetOf<String>()
        val paidArr = obj.optJSONArray("paidPersonIds")
        if (paidArr != null) {
            for (i in 0 until paidArr.length()) paidIds.add(paidArr.getString(i))
        }

        val people = mutableListOf<Person>()
        val peopleArr = obj.optJSONArray("activePeople")
        if (peopleArr != null) {
            for (i in 0 until peopleArr.length()) {
                val p = peopleArr.getJSONObject(i)
                people.add(
                    Person(
                        id = p.getString("id"),
                        name = p.getString("name"),
                        colorHex = p.optLong("colorHex", PersonPalette.colors[0]),
                        isFavorite = true
                    )
                )
            }
        }

        val items = mutableListOf<BillItem>()
        val itemsArr = obj.optJSONArray("items")
        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val itObj = itemsArr.getJSONObject(i)
                val assigned = mutableSetOf<String>()
                val aArr = itObj.optJSONArray("assignedPersonIds")
                if (aArr != null) {
                    for (j in 0 until aArr.length()) assigned.add(aArr.getString(j))
                }
                val weights = mutableMapOf<String, Int>()
                val wObj = itObj.optJSONObject("assigneeWeights")
                if (wObj != null) {
                    val keys = wObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        weights[k] = wObj.optInt(k, 1)
                    }
                }
                items.add(
                    BillItem(
                        id = itObj.optString("id"),
                        name = itObj.getString("name"),
                        priceCents = itObj.getInt("priceCents"),
                        quantity = itObj.optInt("quantity", 1),
                        assignedPersonIds = assigned,
                        assigneeWeights = weights
                    )
                )
            }
        }

        val tipMode = runCatching {
            TipSplitMode.valueOf(obj.optString("tipSplitMode", TipSplitMode.EVEN_ACROSS_EVERYONE.name))
        }.getOrDefault(TipSplitMode.EVEN_ACROSS_EVERYONE)

        SavedBillRecord(
            id = obj.getString("id"),
            title = obj.optString("title", "Saved Bill"),
            savedAtMillis = obj.optLong("savedAtMillis", System.currentTimeMillis()),
            currencySymbol = obj.optString("currencySymbol", "$"),
            grandTotalCents = obj.optLong("grandTotalCents", 0),
            items = items,
            activePeople = people,
            taxCents = obj.optInt("taxCents", 0),
            discountCents = obj.optInt("discountCents", 0),
            serviceChargeCents = obj.optInt("serviceChargeCents", 0),
            tipPercent = obj.optDouble("tipPercent", 10.0).toFloat(),
            tipSplitMode = tipMode,
            payerPersonId = obj.optString("payerPersonId", "me"),
            paidPersonIds = paidIds
        )
    }.getOrNull()

    companion object {
        private const val PREFS_NAME = "billsplitter_history_v1"
        private const val KEY_HISTORY = "saved_bills_json"
        private const val MAX_HISTORY = 30
    }
}
