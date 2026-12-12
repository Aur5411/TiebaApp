package com.huanchengfly.tieba.post.utils

import com.huanchengfly.tieba.post.api.models.MessageListBean
import androidx.compose.runtime.mutableStateOf
import com.huanchengfly.tieba.post.api.models.protos.Post
import com.huanchengfly.tieba.post.api.models.protos.SubPostList
import com.huanchengfly.tieba.post.api.models.protos.ThreadInfo
import com.huanchengfly.tieba.post.api.models.protos.plainText
import com.huanchengfly.tieba.post.models.database.Block
import com.huanchengfly.tieba.post.models.database.Block.Companion.getKeywords
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import java.util.regex.Pattern

object BlockManager {
    private val blockList: MutableList<Block> = mutableListOf()

    private val versionState = mutableStateOf(0)

    val version: Int
        get() = versionState.value

    val blackList: List<Block>
        get() = blockList.filter { it.category == Block.CATEGORY_BLACK_LIST }

    val blackUserList: List<Block>
        get() = blackList.filter { it.type == Block.TYPE_USER }

    val blackKeywordList: List<Block>
        get() = blackList.filter { it.type == Block.TYPE_KEYWORD }

    fun containsUser(
        userId: Long = 0L,
        userName: String? = null,
    ): Boolean = blackList.any { block ->
        block.type == Block.TYPE_USER &&
                ((userId != 0L && block.uid == userId.toString()) ||
                        (!userName.isNullOrEmpty() && block.username == userName))
    }

    suspend fun addBlock(block: Block): Block {
        val id = DatabaseUtil.insertBlock(block)
        val savedBlock = block.copy(id = id)
        blockList.add(savedBlock)
        versionState.value++
        return savedBlock
    }

    fun addBlockAsync(
        block: Block,
        callback: ((Boolean) -> Unit)? = null,
    ) {
        GlobalScope.launch(Dispatchers.IO) {
            val id = DatabaseUtil.insertBlock(block)
            val savedBlock = block.copy(id = id)
            blockList.add(savedBlock)
            versionState.value++
            callback?.invoke(true)
        }
    }

    suspend fun removeBlock(id: Long) {
        DatabaseUtil.deleteBlockById(id)
        blockList.removeAll { it.id == id }
        versionState.value++
    }

    suspend fun init() {
        blockList.addAll(DatabaseUtil.getAllBlocks())
        versionState.value++
    }

    private fun matchesKeyword(block: Block, content: String): Boolean =
        block.getKeywords().any { keyword ->
            if (keyword.isBlank()) {
                false
            } else if (block.isRegex) {
                try {
                    Pattern.compile(keyword).matcher(content).find()
                } catch (_: Exception) {
                    false
                }
            } else {
                content.contains(keyword)
            }
        }

    fun shouldBlock(content: String): Boolean {
        if (content.isEmpty()) return false
        return blackList.any { it.type == Block.TYPE_KEYWORD && matchesKeyword(it, content) }
    }

    fun shouldBlock(userId: Long = 0L, userName: String? = null): Boolean {
        val matched = { block: Block ->
            !block.isRegex &&
                    block.type == Block.TYPE_USER &&
                    ((userId != 0L && block.uid == userId.toString()) ||
                            (!userName.isNullOrEmpty() && block.username == userName))
        }
        return blackList.any(matched)
    }

    fun ThreadInfo.shouldBlock(): Boolean =
        shouldBlock(
            authorId.takeIf { it != 0L } ?: (author?.id ?: -1),
            author?.name?.ifEmpty { author.nameShow }
        )

    fun Post.shouldBlockByAuthor(): Boolean =
        shouldBlock(
            author_id.takeIf { it != 0L } ?: (author?.id ?: -1),
            author?.name?.ifEmpty { author.nameShow }
        )

    fun Post.shouldBlock(): Boolean =
        shouldBlockByAuthor() || (floor > 1 && shouldBlock(content.plainText))

    fun Post.shouldBlockByKeyword(): Boolean =
        floor > 1 && shouldBlock(content.plainText)

    fun Post.autoHidden(): Boolean =
        !shouldBlockByAuthor() && shouldBlockByKeyword()

    fun SubPostList.shouldBlockByAuthor(): Boolean =
        shouldBlock(
            author_id.takeIf { it != 0L } ?: (author?.id ?: -1),
            author?.name?.ifEmpty { author.nameShow }
        )

    fun SubPostList.shouldBlock(): Boolean =
        shouldBlockByAuthor() || shouldBlock(content.plainText)

    fun SubPostList.shouldBlockByKeyword(): Boolean =
        shouldBlock(content.plainText)

    fun SubPostList.autoHidden(): Boolean =
        !shouldBlockByAuthor() && shouldBlockByKeyword()

    fun MessageListBean.MessageInfoBean.shouldBlock(): Boolean =
        shouldBlock(content.orEmpty()) || shouldBlock(
            this.replyer?.id?.toLongOrNull() ?: -1,
            this.replyer?.name?.ifEmpty { this.replyer.nameShow }
        )
}
