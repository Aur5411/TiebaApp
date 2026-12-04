package com.huanchengfly.tieba.post.utils

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.huanchengfly.tieba.post.R
import kotlinx.coroutines.flow.first

/**
 * 底部导航的显示项与顺序。
 *
 * 「顺序」和「是否显示」拆成两个偏好存，互不覆盖：
 * - [AppPreferencesUtils.mainNavOrder]：完整的四项顺序，永远保存四个 id，
 *   用户上下移动只会改这个列表的次序，不会因为隐藏某一项而丢掉它原来的位置。
 * - [AppPreferencesUtils.mainNavHidden]：被隐藏的 id 列表。
 *
 * 这样「全部隐藏」之后再逐个打开，顺序仍然是用户之前设定的那个顺序。
 */
object MainNavUtil {

    const val ID_HOME = "home"
    const val ID_EXPLORE = "explore"
    const val ID_NOTIFICATION = "notification"
    const val ID_USER = "user"

    val ALL_IDS = listOf(ID_HOME, ID_EXPLORE, ID_NOTIFICATION, ID_USER)

    const val DEFAULT_ORDER = "home,explore,notification,user"

    const val KEY_ORDER = "main_nav_order"
    const val KEY_HIDDEN = "main_nav_hidden"

    /**
     * 解析顺序偏好。返回值永远是四项齐全的列表：
     * 偏好里缺失的 id 会按 [ALL_IDS] 的默认顺序追加到末尾，
     * 未知 id 与重复 id 会被丢掉。
     */
    fun normalize(raw: String?): List<String> {
        val saved = if (raw.isNullOrBlank()) emptyList() else raw.split(',')
            .map { it.trim() }
            .filter { it in ALL_IDS }
            .distinct()
        return saved + ALL_IDS.filterNot { it in saved }
    }

    /** 解析隐藏列表；未知 id 会被丢掉。 */
    fun parseHidden(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(',')
            .map { it.trim() }
            .filter { it in ALL_IDS }
            .distinct()
    }

    fun serialize(ids: List<String>): String =
        ids.filter { it in ALL_IDS }.distinct().joinToString(",")

    /**
     * 一次性迁移：1.8.7 之前把「已显示项」直接存在顺序偏好里，隐藏等价于从列表里移除。
     *
     * 迁移只在 main_nav_hidden 这个键**不存在**时执行一次，写完就不再重复执行，
     * 否则用户把某一项重新打开后（隐藏列表变空）会被旧数据又算回隐藏。
     */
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

    /** 把 [from] 位置的元素移动到 [to] 位置，越界时原样返回。 */
    fun move(ids: List<String>, from: Int, to: Int): List<String> {
        if (from == to || from !in ids.indices || to !in ids.indices) return ids
        val result = ids.toMutableList()
        val item = result.removeAt(from)
        result.add(to, item)
        return result
    }
}
