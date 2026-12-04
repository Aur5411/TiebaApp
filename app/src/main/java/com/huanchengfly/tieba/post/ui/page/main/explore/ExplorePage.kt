package com.huanchengfly.tieba.post.ui.page.main.explore

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.FloatingActionButton
import androidx.compose.material.Icon
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Scaffold
import androidx.compose.material.Tab
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.fastForEachIndexed
import androidx.datastore.preferences.core.booleanPreferencesKey
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.arch.GlobalEvent
import com.huanchengfly.tieba.post.arch.emitGlobalEvent
import com.huanchengfly.tieba.post.arch.onGlobalEvent
import com.huanchengfly.tieba.post.rememberPreferenceAsState
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.SearchPageDestination
import com.huanchengfly.tieba.post.ui.page.hottopic.list.HotTopicTabPage
import com.huanchengfly.tieba.post.ui.page.main.explore.concern.ConcernPage
import com.huanchengfly.tieba.post.ui.page.main.explore.personalized.PersonalizedPage
import com.huanchengfly.tieba.post.ui.page.searchuser.SearchUserTabPage
import com.huanchengfly.tieba.post.ui.widgets.compose.ActionItem
import com.huanchengfly.tieba.post.ui.widgets.compose.LazyLoadHorizontalPager
import com.huanchengfly.tieba.post.ui.widgets.compose.PagerTabIndicator
import com.huanchengfly.tieba.post.ui.widgets.compose.ScrollableTabRow
import com.huanchengfly.tieba.post.ui.widgets.compose.Toolbar
import com.huanchengfly.tieba.post.ui.widgets.compose.toolboxAccountNavIconIfCompact
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch


@Immutable
data class ExplorePageItem(
    val id: String,
    val name: @Composable (selected: Boolean) -> Unit,
    val content: @Composable () -> Unit,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExplorePageTab(
    pagerState: PagerState,
    pages: ImmutableList<ExplorePageItem>,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()

    // 用 ScrollableTabRow 而不是定宽 TabRow：
    // 原来写死 width(76.dp * pages.size)，4 个页签时总宽超出 Toolbar 标题槽，
    // 每个 Tab 被压到只剩几个 dp，中文就按字换行变成竖排了。
    // ScrollableTabRow 按文字自然宽度测量、超宽时横向滚动，不会再被压窄。
    ScrollableTabRow(
        selectedTabIndex = pagerState.currentPage,
        indicator = { tabPositions ->
            PagerTabIndicator(
                pagerState = pagerState,
                tabPositions = tabPositions
            )
        },
        divider = {},
        edgePadding = 0.dp,
        backgroundColor = Color.Transparent,
        contentColor = ExtendedTheme.colors.onTopBar,
        // 限宽而不是定宽：ScrollableTabRow 内部会 fillMaxWidth，不加约束会铺满整个
        // Toolbar 盖住左上角入口和右上角搜索；限到 N 个页签的自然总宽即可。
        modifier = modifier.widthIn(max = 76.dp * pages.size),
    ) {
        pages.fastForEachIndexed { index, item ->
            Tab(
                text = { item.name(pagerState.currentPage == index) },
                selected = pagerState.currentPage == index,
                onClick = {
                    coroutineScope.launch {
                        if (pagerState.currentPage == index) {
                            emitGlobalEvent(GlobalEvent.Refresh(item.id))
                        } else {
                            pagerState.animateScrollToPage(index)
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun TabText(
    text: String,
    selected: Boolean
) {
    val style = MaterialTheme.typography.button.copy(
        letterSpacing = 0.75.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        textAlign = TextAlign.Center
    )
    // 单行显示，绝不按字符折行（否则页签一多，中文会一个字一行变成竖排）。
    Text(
        text = text,
        style = style,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ExplorePage() {
    val account = LocalAccount.current
    val navigator = LocalNavigator.current

    val loggedIn = remember(account) { account != null }

    // 页签的显示开关来自设置，改完设置要立刻生效，所以用可观测的偏好状态，
    // 并且参与 remember 的 key，否则 pages 会被缓存住、用户会觉得开关没反应。
    val hidePersonalized by rememberPreferenceAsState(
        key = booleanPreferencesKey("hide_explore_personalized"),
        defaultValue = false
    )
    val hideConcern by rememberPreferenceAsState(
        key = booleanPreferencesKey("hide_explore_concern"),
        defaultValue = false
    )
    val hideSearchUser by rememberPreferenceAsState(
        key = booleanPreferencesKey("hide_explore_search_user"),
        defaultValue = false
    )
    // 悬浮刷新按钮：默认关闭，在设置里打开后才显示。
    val homeRefreshFab by rememberPreferenceAsState(
        key = booleanPreferencesKey("home_refresh_fab"),
        defaultValue = false
    )

    val pages = remember(loggedIn, hidePersonalized, hideConcern, hideSearchUser) {
        listOfNotNull(
            if (hidePersonalized) null else ExplorePageItem(
                "personalized",
                { TabText(text = stringResource(id = R.string.title_personalized), selected = it) },
                { PersonalizedPage() }
            ),
            // 热榜固定放在第二页签
            ExplorePageItem(
                "hot",
                { TabText(text = stringResource(id = R.string.title_hot), selected = it) },
                { HotTopicTabPage() }
            ),
            if (loggedIn && !hideConcern) ExplorePageItem(
                "concern",
                { TabText(text = stringResource(id = R.string.title_concern), selected = it) },
                { ConcernPage() }
            ) else null,
            if (hideSearchUser) null else ExplorePageItem(
                "searchuser",
                { TabText(text = stringResource(id = R.string.title_search_user), selected = it) },
                { SearchUserTabPage() }
            ),
        ).toImmutableList()
    }
    // 万一用户把能隐藏的都隐藏了（热榜不可隐藏，所以这里实际不会为空），
    // 仍然要给出一个兜底的 pager 页数，避免 pages.size == 0 时 rememberPagerState 崩掉。
    val pagerState = rememberPagerState(initialPage = 0) { pages.size.coerceAtLeast(1) }
    val coroutineScope = rememberCoroutineScope()

    onGlobalEvent<GlobalEvent.Refresh>(
        filter = { it.key == "home" }
    ) {
        val page = pages.getOrNull(pagerState.currentPage) ?: pages.firstOrNull()
        if (page != null) {
            coroutineScope.emitGlobalEvent(GlobalEvent.Refresh(page.id))
        }
    }

    Scaffold(
        backgroundColor = Color.Transparent,
        topBar = {
            Toolbar(
                title = { ExplorePageTab(pagerState = pagerState, pages = pages) },
                navigationIcon = toolboxAccountNavIconIfCompact(navigator),
                actions = {
                    ActionItem(
                        icon = Icons.Rounded.Search,
                        contentDescription = stringResource(id = R.string.title_search)
                    ) {
                        navigator.navigate(SearchPageDestination)
                    }
                },
            )
        },
        modifier = Modifier.fillMaxSize(),
        floatingActionButton = {
            if (homeRefreshFab) {
                FloatingActionButton(
                    onClick = {
                        val page = pages.getOrNull(pagerState.currentPage) ?: pages.firstOrNull()
                        if (page != null) {
                            coroutineScope.emitGlobalEvent(GlobalEvent.Refresh(page.id))
                        }
                    },
                    backgroundColor = ExtendedTheme.colors.windowBackground,
                    contentColor = ExtendedTheme.colors.primary,
                    modifier = Modifier.navigationBarsPadding()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(id = R.string.title_refresh)
                    )
                }
            }
        },
    ) { paddingValues ->
        LazyLoadHorizontalPager(
            contentPadding = paddingValues,
            state = pagerState,
            key = { pages[it].id },
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.Top,
            userScrollEnabled = true,
        ) {
            pages[it].content()
        }
    }
}
