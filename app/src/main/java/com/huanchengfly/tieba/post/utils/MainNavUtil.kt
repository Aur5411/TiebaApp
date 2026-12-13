package com.huanchengfly.tieba.post.utils

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.huanchengfly.tieba.post.R
import kotlinx.coroutines.flow.first

object MainNavUtil {

    const val ID_HOME = "home"
    const val ID_EXPLORE = "explore"
    const val ID_NOTIFICATION = "notification"
    const val ID_USER = "user"

    val ALL_IDS = listOf(ID_HOME, ID_EXPLORE, ID_NOTIFICATION, ID_USER)

    const val DEFAULT_ORDER = "home,explore,notification,user"

    const val KEY_ORDER = "main_nav_order"
    const val KEY_HIDDEN = "main_nav_hidden"

    @Volatile
    var lastTabCache: String? = null

    @Volatile
    var appliedStartIdCache: String? = null

    val START_PAGE_IDS = listOf(ID_HOME, ID_EXPLORE, ID_NOTIFICATION)

    fun normalize(raw: String?): List<String> {
        val saved = if (raw.isNullOrBlank()) emptyList() else raw.split(',')
            .map { it.trim() }
            .filter { it in ALL_IDS }
            .distinct()
        return saved + ALL_IDS.filterNot { it in saved }
    }

    fun parseHidden(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(',')
            .map { it.trim() }
            .filter { it in ALL_IDS }
            .distinct()
    }

    fun serialize(ids: List<String>): String =
        ids.filter { it in ALL_IDS }.distinct().joinToString(",")

    suspend fun migrateIfNeeded(dataStore: DataStore<Preferences>) {
        val prefs = dataStore.data.first()
        val orderKey = stringPreferencesKey(KEY_ORDER)
        val hiddenKey = stringPreferencesKey(KEY_HIDDEN)
        if (prefs.contains(hiddenKey)) return
        val legacy = prefs[orderKey]
        val hidden = when {
            legacy == null -> ""
            legacy.isBlank() -> serialize(ALL_IDS)
            else -> {
                val shown = legacy.split(',')
                    .map { it.trim() }
                    .filter { it in ALL_IDS }
                serialize(ALL_IDS.filterNot { it in shown })
            }
        }
        dataStore.edit {
            it[orderKey] = serialize(normalize(legacy))
            it[hiddenKey] = hidden
        }
    }

    fun iconRes(id: String): Int = when (id) {
        ID_HOME -> R.drawable.ic_animated_rounded_home
        ID_EXPLORE -> R.drawable.ic_animated_rounded_inventory_2
        ID_NOTIFICATION -> R.drawable.ic_animated_rounded_notifications
        else -> R.drawable.ic_animated_rounded_person
    }

    fun titleRes(id: String): Int = when (id) {
        ID_HOME -> R.string.title_main
        ID_EXPLORE -> R.string.title_explore
        ID_NOTIFICATION -> R.string.title_notifications
        else -> R.string.title_user
    }

    fun startIdOf(defaultStart: Int): String =
        START_PAGE_IDS.getOrElse(defaultStart) { ID_HOME }

    fun buildPageIds(orderedIds: List<String>, startId: String): List<String> {
        val ids = orderedIds.ifEmpty { listOf(ID_HOME) }
        return if (startId in ids) ids else listOf(startId) + ids
    }

    fun resolveStartPage(startId: String, pageIds: List<String>): Int =
        pageIds.indexOf(startId).coerceAtLeast(0)

    fun move(ids: List<String>, from: Int, to: Int): List<String> {
        if (from == to || from !in ids.indices || to !in ids.indices) return ids
        val result = ids.toMutableList()
        val item = result.removeAt(from)
        result.add(to, item)
        return result
    }
}
