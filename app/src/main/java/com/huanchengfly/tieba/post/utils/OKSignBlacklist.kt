package com.huanchengfly.tieba.post.utils

import android.content.Context

object OKSignBlacklist {

    private const val SEPARATOR = ","

    private fun parse(raw: String?): Set<String> =
        raw.orEmpty()
            .split(SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.lowercase() }
            .toSet()

    fun getList(context: Context): List<String> =
        context.appPreferences.oksignBlacklist
            .orEmpty()
            .split(SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun contains(context: Context, forumName: String?): Boolean {
        if (forumName.isNullOrBlank()) return false
        return parse(context.appPreferences.oksignBlacklist).contains(forumName.trim().lowercase())
    }

    fun add(context: Context, forumName: String): Boolean {
        val name = forumName.trim()
        if (name.isEmpty()) return false
        val current = getList(context)
        if (current.any { it.equals(name, ignoreCase = true) }) return false
        context.appPreferences.oksignBlacklist = (current + name).joinToString(SEPARATOR)
        return true
    }

    fun remove(context: Context, forumName: String): Boolean {
        val current = getList(context)
        val next = current.filterNot { it.equals(forumName.trim(), ignoreCase = true) }
        if (next.size == current.size) return false
        context.appPreferences.oksignBlacklist = next.joinToString(SEPARATOR)
        return true
    }

    fun setAll(context: Context, names: List<String>) {
        context.appPreferences.oksignBlacklist = names
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(SEPARATOR)
    }
}
