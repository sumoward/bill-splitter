package com.billsplitter.app.data

import android.content.Context
import com.billsplitter.app.model.Person
import com.billsplitter.app.model.PersonPalette

/**
 * Lightweight local persistence for favorite diners (defaults to Me, Brian, Lexi, Denise, Sam, Jordan).
 */
class FavoritesStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadFavorites(): List<Person> {
        val raw = prefs.getString(KEY_FAVORITES, null) ?: return PersonPalette.defaultFavorites
        val parsed = raw.split(ENTRY_SEP).mapNotNull { entry ->
            val parts = entry.split(FIELD_SEP)
            if (parts.size < 3) return@mapNotNull null
            val id = parts[0]
            val name = parts[1]
            val storedColor = parts[2].toLongOrNull() ?: PersonPalette.colors.first()
            val migratedColor = when (storedColor) {
                0xFFE65100L -> PersonPalette.colors[0] // Legacy orange -> Deep Teal
                0xFFEF6C00L -> PersonPalette.colors[6] // Legacy amber -> Cool Slate
                else -> storedColor
            }
            Person(id = id, name = name, colorHex = migratedColor, isFavorite = true)
        }
        return parsed.ifEmpty { PersonPalette.defaultFavorites }
    }

    fun saveFavorites(people: List<Person>) {
        val encoded = people.joinToString(ENTRY_SEP) { person ->
            val safeName = person.name.replace(FIELD_SEP, " ").replace(ENTRY_SEP, " ").trim()
            "${person.id}$FIELD_SEP$safeName$FIELD_SEP${person.colorHex}"
        }
        prefs.edit().putString(KEY_FAVORITES, encoded).apply()
    }

    companion object {
        private const val PREFS_NAME = "billsplitter_prefs"
        private const val KEY_FAVORITES = "favorite_people_v1"
        private const val ENTRY_SEP = "\n"
        private const val FIELD_SEP = "|"
    }
}
