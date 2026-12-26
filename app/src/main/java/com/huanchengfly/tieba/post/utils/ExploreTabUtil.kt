package com.huanchengfly.tieba.post.utils

import com.huanchengfly.tieba.post.R

object ExploreTabUtil {

    const val ID_PERSONALIZED = "personalized"
    const val ID_HOT = "hot"
    const val ID_CONCERN = "concern"
    const val ID_SEARCH_USER = "searchuser"

    val ALL_IDS = listOf(ID_PERSONALIZED, ID_HOT, ID_CONCERN, ID_SEARCH_USER)

    const val DEFAULT_ORDER = "personalized,hot,concern,searchuser"

    const val KEY_ORDER = "explore_tab_order"

    fun normalize(raw: String?): List<String> {
        val saved = if (raw.isNullOrBlank()) emptyList() else raw.split(',')
            .map { it.trim() }
            .filter { it in ALL_IDS }
            .distinct()
        return saved + ALL_IDS.filterNot { it in saved }
    }

    fun serialize(ids: List<String>): String =
        ids.filter { it in ALL_IDS }.distinct().joinToString(",")

    fun titleRes(id: String): Int = when (id) {
        ID_PERSONALIZED -> R.string.title_personalized
        ID_HOT -> R.string.title_hot
        ID_CONCERN -> R.string.title_concern
        else -> R.string.title_search_user
    }

    fun hideKey(id: String): String = when (id) {
        ID_PERSONALIZED -> "hide_explore_personalized"
        ID_HOT -> "hide_explore_hot"
        ID_CONCERN -> "hide_explore_concern"
        else -> "hide_explore_search_user"
    }

    fun move(ids: List<String>, from: Int, to: Int): List<String> {
        if (from == to || from !in ids.indices || to !in ids.indices) return ids
        val result = ids.toMutableList()
        val item = result.removeAt(from)
        result.add(to, item)
        return result
    }
}
