package cz.olda.doday.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime

private val Context.inboxStore: DataStore<Preferences> by preferencesDataStore("inbox")

private val ITEMS = stringPreferencesKey("items")

/**
 * The Inbox on Olda's phone, until the task app shares its own.
 *
 * Deliberately the cheapest honest thing: a JSON array in DataStore. Phase 4 builds the real
 * Inbox on top of this interface and Phase 6 replaces the implementation with the task app's
 * data, so anything cleverer here would be written twice and thrown away once.
 *
 * JSON rather than a line format because a captured title is whatever Olda typed, separators
 * and all, and `org.json` is already in the app — `HolidayRepository` parses with it.
 */
class LocalInbox(private val context: Context) : InboxSource {

    override val items: Flow<List<InboxItem>> =
        context.inboxStore.data.map { it[ITEMS].orEmpty().toItems() }

    override suspend fun add(item: InboxItem) {
        context.inboxStore.edit { stored ->
            stored[ITEMS] = (stored[ITEMS].orEmpty().toItems() + item).toJson()
        }
    }

    override suspend fun remove(id: String) {
        context.inboxStore.edit { stored ->
            stored[ITEMS] = stored[ITEMS].orEmpty().toItems().filterNot { it.id == id }.toJson()
        }
    }
}

private fun String.toItems(): List<InboxItem> {
    if (isBlank()) return emptyList()
    return runCatching {
        val array = JSONArray(this)
        (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            InboxItem(
                id = item.getString("id"),
                title = item.getString("title"),
                lengthMinutes = item.getInt("length"),
                wishedFor = item.optString("wished").takeIf { it.isNotBlank() }
                    ?.let { LocalDateTime.parse(it) },
            )
        }
        // Unreadable stored text loses the Inbox rather than crashing the app on every start;
        // nothing else in Do-day writes this file, so it would mean the file itself is damaged.
    }.getOrDefault(emptyList())
}

private fun List<InboxItem>.toJson(): String {
    val array = JSONArray()
    forEach { item ->
        array.put(
            JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("length", item.lengthMinutes)
                put("wished", item.wishedFor?.toString().orEmpty())
            },
        )
    }
    return array.toString()
}
