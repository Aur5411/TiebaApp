package com.huanchengfly.tieba.post.ui.page.main.explore

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.datastore.preferences.core.stringPreferencesKey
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
import com.huanchengfly.tieba.post.utils.ExploreTabUtil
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

    val hidePersonalized by rememberPreferenceAsState(
        key = booleanPreferencesKey(ExploreTabUtil.hideKey(ExploreTabUtil.ID_PERSONALIZED)),
        defaultValue = false
    )
    val hideHot by rememberPreferenceAsState(
        key = booleanPreferencesKey(ExploreTabUtil.hideKey(ExploreTabUtil.ID_HOT)),
        defaultValue = false
    )
    val hideConcern by rememberPreferenceAsState(
        key = booleanPreferencesKey(ExploreTabUtil.hideKey(ExploreTabUtil.ID_CONCERN)),
        defaultValue = false
    )
    val hideSearchUser by rememberPreferenceAsState(
        key = booleanPreferencesKey(ExploreTabUtil.hideKey(ExploreTabUtil.ID_SEARCH_USER)),
        defaultValue = false
    )
    val tabOrderRaw by rememberPreferenceAsState(
        key = stringPreferencesKey(ExploreTabUtil.KEY_ORDER),
        defaultValue = ExploreTabUtil.DEFAULT_ORDER
    )
    val tabOrder = remember(tabOrderRaw) { ExploreTabUtil.normalize(tabOrderRaw) }

    val homeRefreshFab by rememberPreferenceAsState(
        key = booleanPreferencesKey("home_refresh_fab"),
        defaultValue = false
    )

    val pages = remember(loggedIn, hidePersonalized, hideHot, hideConcern, hideSearchUser, tabOrder) {
        tabOrder.mapNotNull { id ->
            when (id) {
                ExploreTabUtil.ID_PERSONALIZED -> if (hidePersonalized) null else ExplorePageItem(
                    id,
                    { TabText(text = stringResource(id = R.string.title_personalized), selected = it) },
                    { PersonalizedPage() }
                )

                ExploreTabUtil.ID_HOT -> if (hideHot) null else ExplorePageItem(
                    id,
                    { TabText(text = stringResource(id = R.string.title_hot), selected = it) },
                    { HotTopicTabPage() }
                )

                ExploreTabUtil.ID_CONCERN -> if (!loggedIn || hideConcern) null else ExplorePageItem(
                    id,
                    { TabText(text = stringResource(id = R.string.title_concern), selected = it) },
                    { ConcernPage() }
                )

                ExploreTabUtil.ID_SEARCH_USER -> if (hideSearchUser) null else ExplorePageItem(
                    id,
                    { TabText(text = stringResource(id = R.string.title_search_user), selected = it) },
                    { SearchUserTabPage() }
                )

                else -> null
            }
        }.toImmutableList()
    }

    val pagerState = rememberPagerState(initialPage = 0) { pages.size.coerceAtLeast(1) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(pages.size) {
        if (pages.isNotEmpty() && pagerState.currentPage > pages.lastIndex) {
            pagerState.scrollToPage(pages.lastIndex)
        }
    }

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
                title = {
                    if (pages.isNotEmpty()) {
                        ExplorePageTab(pagerState = pagerState, pages = pages)
                    }
                },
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
            if (homeRefreshFab && pages.isNotEmpty()) {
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
        if (pages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(id = R.string.tip_explore_tabs_empty),
                    style = MaterialTheme.typography.body2,
                    color = ExtendedTheme.colors.textSecondary
                )
            }
        } else {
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
}
