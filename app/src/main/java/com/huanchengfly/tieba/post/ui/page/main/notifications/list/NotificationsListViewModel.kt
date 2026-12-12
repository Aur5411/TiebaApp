package com.huanchengfly.tieba.post.ui.page.main.notifications.list

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.ui.util.fastMap
import com.huanchengfly.tieba.post.api.TiebaApi
import com.huanchengfly.tieba.post.api.models.MessageListBean
import com.huanchengfly.tieba.post.api.models.protos.agreeMe.AgreeItem
import com.huanchengfly.tieba.post.api.models.protos.plainText
import com.huanchengfly.tieba.post.api.retrofit.exception.getErrorMessage
import com.huanchengfly.tieba.post.arch.BaseViewModel
import com.huanchengfly.tieba.post.arch.CommonUiEvent
import com.huanchengfly.tieba.post.arch.PartialChange
import com.huanchengfly.tieba.post.arch.PartialChangeProducer
import com.huanchengfly.tieba.post.arch.UiEvent
import com.huanchengfly.tieba.post.arch.UiIntent
import com.huanchengfly.tieba.post.arch.UiState
import com.huanchengfly.tieba.post.utils.BlockManager.shouldBlock
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapConcat
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

abstract class NotificationsListViewModel :
    BaseViewModel<NotificationsListUiIntent, NotificationsListPartialChange, NotificationsListUiState, NotificationsListUiEvent>() {

    override fun createInitialState(): NotificationsListUiState = NotificationsListUiState()

    override fun dispatchEvent(partialChange: NotificationsListPartialChange): UiEvent? =
        when (partialChange) {
            is NotificationsListPartialChange.Refresh.Failure -> CommonUiEvent.Toast(partialChange.error.getErrorMessage())
            is NotificationsListPartialChange.LoadMore.Failure -> CommonUiEvent.Toast(partialChange.error.getErrorMessage())
            else -> null
        }
}

@Stable
@HiltViewModel
class ReplyMeListViewModel @Inject constructor() : NotificationsListViewModel() {
    override fun createPartialChangeProducer():
            PartialChangeProducer<NotificationsListUiIntent, NotificationsListPartialChange, NotificationsListUiState> {
        return NotificationsListPartialChangeProducer(NotificationsType.ReplyMe)
    }
}

@Stable
@HiltViewModel
class AtMeListViewModel @Inject constructor() : NotificationsListViewModel() {
    override fun createPartialChangeProducer():
            PartialChangeProducer<NotificationsListUiIntent, NotificationsListPartialChange, NotificationsListUiState> {
        return NotificationsListPartialChangeProducer(NotificationsType.AtMe)
    }
}

@Stable
@HiltViewModel
class LikeMeListViewModel @Inject constructor() : NotificationsListViewModel() {
    override fun createPartialChangeProducer():
            PartialChangeProducer<NotificationsListUiIntent, NotificationsListPartialChange, NotificationsListUiState> {
        return NotificationsListPartialChangeProducer(NotificationsType.LikeMe)
    }
}

private class NotificationsListPartialChangeProducer(private val type: NotificationsType) : PartialChangeProducer<NotificationsListUiIntent, NotificationsListPartialChange, NotificationsListUiState> {
    private var likeCursor: Long = 0L

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun toPartialChangeFlow(intentFlow: Flow<NotificationsListUiIntent>): Flow<NotificationsListPartialChange> =
        merge(
            intentFlow.filterIsInstance<NotificationsListUiIntent.Refresh>().flatMapConcat { produceRefreshPartialChange() },
            intentFlow.filterIsInstance<NotificationsListUiIntent.LoadMore>().flatMapConcat { it.produceLoadMorePartialChange() },
        )

    private fun produceRefreshPartialChange(): Flow<NotificationsListPartialChange.Refresh> =
        loadPage(page = null)
            .map<NotificationPage, NotificationsListPartialChange.Refresh> { page ->
                NotificationsListPartialChange.Refresh.Success(
                    data = page.items,
                    hasMore = page.hasMore
                )
            }
            .onStart { emit(NotificationsListPartialChange.Refresh.Start) }
            .catch { emit(NotificationsListPartialChange.Refresh.Failure(it)) }

    private fun NotificationsListUiIntent.LoadMore.produceLoadMorePartialChange() =
        loadPage(page)
            .map<NotificationPage, NotificationsListPartialChange.LoadMore> { result ->
                NotificationsListPartialChange.LoadMore.Success(
                    currentPage = page,
                    data = result.items,
                    hasMore = result.hasMore
                )
            }
            .onStart { emit(NotificationsListPartialChange.LoadMore.Start) }
            .catch { emit(NotificationsListPartialChange.LoadMore.Failure(currentPage = page, error = it)) }

    private fun loadPage(page: Int?): Flow<NotificationPage> = when (type) {
        NotificationsType.ReplyMe -> TiebaApi.getInstance()
            .let { if (page == null) it.replyMeFlow() else it.replyMeFlow(page = page) }
            .mapMessageList { it.replyList }

        NotificationsType.AtMe -> TiebaApi.getInstance()
            .let { if (page == null) it.atMeFlow() else it.atMeFlow(page = page) }
            .mapMessageList { it.atList }

        NotificationsType.LikeMe -> {
            if (page == null) likeCursor = 0L
            TiebaApi.getInstance().agreeMeFlow(after = likeCursor).map { response ->
                val data = response.data_
                val agreeList = data?.agree_list.orEmpty()
                agreeList.lastOrNull()?.let { likeCursor = it.id }
                NotificationPage(
                    items = agreeList.mapNotNull { it.toMessageItem() },
                    hasMore = data?.has_more == 1
                )
            }
        }
    }

    private fun Flow<MessageListBean>.mapMessageList(
        selector: (MessageListBean) -> List<MessageListBean.MessageInfoBean>?,
    ): Flow<NotificationPage> = map { bean ->
        NotificationPage(
            items = selector(bean).orEmpty().fastMap { MessageItemData(it) },
            hasMore = bean.page?.hasMore == "1"
        )
    }
}

private class NotificationPage(
    val items: List<MessageItemData>,
    val hasMore: Boolean,
)

private fun AgreeItem.toMessageItem(): MessageItemData? {
    val thread = thread_info ?: return null
    val post = post_info ?: return null
    val liker = agreeer ?: return null
    if (thread.id == 0L || post.id == 0L) return null
    return MessageItemData(
        MessageListBean.MessageInfoBean(
            isFloor = if (type == 2) "1" else "0",
            title = thread.title,
            content = post.content.plainText,
            replyer = MessageListBean.ReplyerInfoBean(
                id = liker.id.toString(),
                name = liker.name,
                nameShow = liker.nameShow,
                portrait = liker.portrait,
            ),
            threadId = thread.id.toString(),
            postId = post.id.toString(),
            quotePid = post.quote_id.takeIf { it.isNotBlank() },
            time = time.toString(),
            forumName = thread.forumName,
        )
    )
}

enum class NotificationsType {
    ReplyMe, AtMe, LikeMe
}

sealed interface NotificationsListUiIntent : UiIntent {
    data object Refresh : NotificationsListUiIntent

    data class LoadMore(val page: Int) : NotificationsListUiIntent
}

sealed interface NotificationsListPartialChange : PartialChange<NotificationsListUiState> {
    sealed class Refresh private constructor(): NotificationsListPartialChange {
        override fun reduce(oldState: NotificationsListUiState): NotificationsListUiState =
            when (this) {
                Start -> oldState.copy(isRefreshing = true)
                is Success -> oldState.copy(
                    isRefreshing = false,
                    currentPage = 1,
                    data = data.toImmutableList(),
                    hasMore = hasMore
                )

                is Failure -> oldState.copy(isRefreshing = false)
            }

        data object Start : Refresh()

        data class Success(
            val data: List<MessageItemData>,
            val hasMore: Boolean,
        ) : Refresh()

        data class Failure(
            val error: Throwable,
        ) : Refresh()
    }

    sealed class LoadMore private constructor(): NotificationsListPartialChange {
        override fun reduce(oldState: NotificationsListUiState): NotificationsListUiState =
            when (this) {
                Start -> oldState.copy(isLoadingMore = true)
                is Success -> {
                    val uniqueData = data.filter { item ->
                        oldState.data.none { it.info == item.info }
                    }
                    oldState.copy(
                        isLoadingMore = false,
                        currentPage = currentPage,
                        data = (oldState.data + uniqueData).toImmutableList(),
                        hasMore = hasMore
                    )
                }

                is Failure -> oldState.copy(isLoadingMore = false)
            }

        data object Start : LoadMore()

        data class Success(
            val currentPage: Int,
            val data: List<MessageItemData>,
            val hasMore: Boolean,
        ) : LoadMore()

        data class Failure(
            val currentPage: Int,
            val error: Throwable,
        ) : LoadMore()
    }
}

@Immutable
data class MessageItemData(
    val info: MessageListBean.MessageInfoBean,
    val blocked: Boolean = info.shouldBlock(),
)

data class NotificationsListUiState(
    val isRefreshing: Boolean = true,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val hasMore: Boolean = true,
    val data: ImmutableList<MessageItemData> = persistentListOf(),
) : UiState

sealed interface NotificationsListUiEvent : UiEvent
