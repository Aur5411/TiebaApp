package com.huanchengfly.tieba.post.utils

import android.content.Context

/**
 * 签到黑名单。
 *
 * 有的吧被封禁后无法签到，自动签到每次都会尝试并报错，这里维护一个吧名黑名单，
 * 命中名单的吧在 [IOKSigner] 组装签到任务时直接跳过。
 *
 * 存储用逗号分隔的字符串，吧名不区分大小写匹配。
 */
object OKSignBlacklist {

    private const val SEPARATOR = ","

    private fun parse(raw: String?): Set<String> =
        raw.orEmpty()
            .split(SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { it.lowercase() }
            .toSet()

    /** 当前黑名单（原始顺序，用于设置界面展示）。 */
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

    /** 整体覆盖（设置页批量编辑用）。 */
    fun setAll(context: Context, names: List<String>) {
        context.appPreferences.oksignBlacklist = names
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .joinToString(SEPARATOR)
    }
}
