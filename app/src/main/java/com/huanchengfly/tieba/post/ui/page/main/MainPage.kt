package com.huanchengfly.tieba.post.ui.page.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.graphics.ExperimentalAnimationGraphicsApi
import androidx.compose.animation.graphics.res.animatedVectorResource
import androidx.compose.animation.graphics.vector.AnimatedImageVector
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.huanchengfly.tieba.post.LocalDevicePosture
import com.huanchengfly.tieba.post.LocalNotificationCountFlow
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.arch.BaseComposeActivity.Companion.LocalWindowSizeClass
import com.huanchengfly.tieba.post.arch.GlobalEvent
import com.huanchengfly.tieba.post.arch.collectPartialAsState
import com.huanchengfly.tieba.post.arch.emitGlobalEvent
import com.huanchengfly.tieba.post.arch.pageViewModel
import com.huanchengfly.tieba.post.rememberPreferenceAsState
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.WindowHeightSizeClass
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.WindowWidthSizeClass
import com.huanchengfly.tieba.post.ui.page.ProvideNavigator
import com.huanchengfly.tieba.post.ui.page.main.explore.ExplorePage
import com.huanchengfly.tieba.post.ui.page.main.home.HomePage
import com.huanchengfly.tieba.post.ui.page.main.home.HomeUiIntent
import com.huanchengfly.tieba.post.ui.page.main.home.HomeViewModel
import com.huanchengfly.tieba.post.ui.page.main.notifications.NotificationsPage
import com.huanchengfly.tieba.post.ui.page.main.user.UserPage
import com.huanchengfly.tieba.post.ui.utils.DevicePosture
import com.huanchengfly.tieba.post.ui.utils.MainNavigationContentPosition
import com.huanchengfly.tieba.post.ui.utils.MainNavigationType
import com.huanchengfly.tieba.post.ui.widgets.compose.LazyLoadHorizontalPager
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.utils.MainNavUtil
import com.huanchengfly.tieba.post.utils.appPreferences
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.annotation.RootNavGraph
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import com.huanchengfly.tieba.post.utils.AccountUtil.LocalAccount

@Composable
private fun NavigationWrapper(
    currentPosition: Int,
    onChangePosition: (position: Int) -> Unit,
    onReselected: (position: Int) -> Unit,
    navigationItems: ImmutableList<NavigationItem>,
    navigationType: MainNavigationType,
    navigationContentPosition: MainNavigationContentPosition,
    content: @Composable () -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        // 入口全部隐藏时不渲染任何导航容器，只留内容区。
        AnimatedVisibility(
            visible = navigationItems.isNotEmpty() &&
                    navigationType == MainNavigationType.PERMANENT_NAVIGATION_DRAWER
        ) {
            NavigationDrawerContent(
                currentPosition = currentPosition,
                onChangePosition = onChangePosition,
                onReselected = onReselected,
                navigationItems = navigationItems,
                navigationContentPosition = navigationContentPosition
            )
        }
        AnimatedVisibility(
            visible = navigationItems.isNotEmpty() &&
                    navigationType == MainNavigationType.NAVIGATION_RAIL
        ) {
            NavigationRail(
                currentPosition = currentPosition,
                onChangePosition = onChangePosition,
                onReselected = onReselected,
                navigationItems = navigationItems,
                navigationContentPosition = navigationContentPosition
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalAnimationGraphicsApi::class)
@RootNavGraph(start = true)
@Destination
@Composable
fun MainPage(
    navigator: DestinationsNavigator,
    viewModel: MainViewModel = pageViewModel<MainUiIntent, MainViewModel>(emptyList()),
) {
    val windowSizeClass = LocalWindowSizeClass.current
    val account = LocalAccount.current
    val windowHeightSizeClass by rememberUpdatedState(newValue = windowSizeClass.heightSizeClass)
    val windowWidthSizeClass by rememberUpdatedState(newValue = windowSizeClass.widthSizeClass)
    val foldingDevicePosture by LocalDevicePosture.current

    val messageCount by viewModel.uiState.collectPartialAsState(
        prop1 = MainUiState::messageCount,
        initial = 0
    )

    val notificationCountFlow = LocalNotificationCountFlow.current
    LaunchedEffect(null) {
        notificationCountFlow.collect {
            viewModel.send(MainUiIntent.NewMessage.Receive(it))
        }
    }

    // 老版本把「已显示项」直接写在 main_nav_order 里，进主界面时一次性迁移到
    // 「完整顺序 + 隐藏列表」两个键，之后隐藏/显示就不会再打乱之前排好的顺序。
    val context = LocalContext.current
    LaunchedEffect(null) {
        MainNavUtil.migrateIfNeeded(context.dataStore)
    }

    val hideExplore by rememberPreferenceAsState(
        key = booleanPreferencesKey("hideExplore"),
        defaultValue = context.appPreferences.hideExplore
    )
    val defaultStart by rememberPreferenceAsState(
        key = intPreferencesKey("defaultStart"),
        defaultValue = context.appPreferences.defaultStart
    )
    val mainNavOrderRaw by rememberPreferenceAsState(
        key = stringPreferencesKey("main_nav_order"),
        defaultValue = MainNavUtil.DEFAULT_ORDER
    )
    val mainNavHiddenRaw by rememberPreferenceAsState(
        key = stringPreferencesKey("main_nav_hidden"),
        defaultValue = ""
    )
    // 顺序与显示拆成两个偏好：
    // main_nav_order 永远保存四项的排列，main_nav_hidden 只记录被隐藏的 id。
    // 这样「全部隐藏」之后重新打开，顺序不会被重置成打开的顺序。
    val navOrder = remember(mainNavOrderRaw) { MainNavUtil.normalize(mainNavOrderRaw) }
    // 老数据已在上面的 migrateIfNeeded 里迁移过，这里直接读隐藏列表。
    val navHidden = remember(mainNavHiddenRaw) { MainNavUtil.parseHidden(mainNavHiddenRaw) }
    val showBottomNavigation = navHidden.size < MainNavUtil.ALL_IDS.size
    val orderedIds = remember(navOrder, navHidden, hideExplore) {
        val visible = navOrder.filterNot { it in navHidden }.ifEmpty { listOf(MainNavUtil.ID_HOME) }
        // 兼容旧的 hideExplore 开关：它等价于把「动态」从底栏移除；
        // 但全部隐藏时「动态」是唯一的兜底页，不能被它删掉。
        if (hideExplore) {
            visible.filterNot { it == MainNavUtil.ID_HOME }.ifEmpty { listOf(MainNavUtil.ID_HOME) }
        } else {
            visible
        }
    }
    val pageCount = orderedIds.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(
        pageCount = { pageCount },
        // 设置项 defaultStart：0=首页(动态)、1=进吧、2=消息。
        initialPage = defaultStart.coerceIn(0, pageCount - 1)
    )

    // 底栏项目数变化（隐藏/显示/调序）后，把停留页夹回有效范围，避免越界崩溃。
    LaunchedEffect(pageCount) {
        if (pagerState.currentPage > pageCount - 1) {
            pagerState.scrollToPage(pageCount - 1)
        }
    }

    val homeViewModel = if (account != null) {
        pageViewModel<HomeUiIntent, HomeViewModel>(listOf(HomeUiIntent.Refresh))
    } else pageViewModel()

    val coroutineScope = rememberCoroutineScope()
    val themeColors = ExtendedTheme.colors
    val navigationItems: ImmutableList<NavigationItem> = remember(orderedIds, messageCount) {
        orderedIds.map { id ->
            when (id) {
                MainNavUtil.ID_HOME -> NavigationItem(
                    id = id,
                    icon = {
                        AnimatedImageVector.animatedVectorResource(id = R.drawable.ic_animated_rounded_home)
                    },
                    title = { stringResource(id = R.string.title_main) },
                    content = {
                        ExplorePage()
                    }
                )

                MainNavUtil.ID_EXPLORE -> NavigationItem(
                    id = id,
                    icon = {
                        AnimatedImageVector.animatedVectorResource(id = R.drawable.ic_animated_rounded_inventory_2)
                    },
                    title = { stringResource(id = R.string.title_explore) },
                    content = {
                        HomePage(viewModel = homeViewModel)
                    }
                )

                MainNavUtil.ID_NOTIFICATION -> NavigationItem(
                    id = id,
                    icon = {
                        AnimatedImageVector.animatedVectorResource(id = R.drawable.ic_animated_rounded_notifications)
                    },
                    title = { stringResource(id = R.string.title_notifications) },
                    badge = messageCount > 0,
                    badgeText = "$messageCount",
                    onClick = {
                        viewModel.send(MainUiIntent.NewMessage.Clear)
                    },
                    content = {
                        NotificationsPage()
                    }
                )

                MainNavUtil.ID_USER -> NavigationItem(
                    id = id,
                    icon = {
                        AnimatedImageVector.animatedVectorResource(id = R.drawable.ic_animated_rounded_person)
                    },
                    title = { stringResource(id = R.string.title_user) },
                    content = {
                        UserPage()
                    }
                )

                else -> error("Unknown navigation id: $id")
            }
        }.toImmutableList()
    }
    val navigationType by remember {
        derivedStateOf {
            when (windowWidthSizeClass) {
                WindowWidthSizeClass.Compact -> {
                    MainNavigationType.BOTTOM_NAVIGATION
                }

                WindowWidthSizeClass.Medium -> {
                    MainNavigationType.NAVIGATION_RAIL
                }

                WindowWidthSizeClass.Expanded -> {
                    if (foldingDevicePosture is DevicePosture.BookPosture) {
                        MainNavigationType.NAVIGATION_RAIL
                    } else {
                        MainNavigationType.PERMANENT_NAVIGATION_DRAWER
                    }
                }

                else -> {
                    MainNavigationType.BOTTOM_NAVIGATION
                }
            }
        }
    }

    /**
     * Content inside Navigation Rail/Drawer can also be positioned at top, bottom or center for
     * ergonomics and reachability depending upon the height of the device.
     */
    val navigationContentPosition by remember {
        derivedStateOf {
            when (windowHeightSizeClass) {
                WindowHeightSizeClass.Compact -> {
                    MainNavigationContentPosition.TOP
                }

                WindowHeightSizeClass.Medium,
                WindowHeightSizeClass.Expanded -> {
                    MainNavigationContentPosition.CENTER
                }

                else -> {
                    MainNavigationContentPosition.TOP
                }
            }
        }
    }
    val onReselected: (Int) -> Unit = {
        coroutineScope.emitGlobalEvent(
            GlobalEvent.Refresh(key = navigationItems[it].id)
        )
    }
    ProvideNavigator(navigator = navigator) {
        NavigationWrapper(
            currentPosition = pagerState.currentPage,
            onChangePosition = { coroutineScope.launch { pagerState.scrollToPage(it) } },
            onReselected = onReselected,
            navigationItems = navigationItems,
            navigationType = navigationType,
            navigationContentPosition = navigationContentPosition
        ) {
            MyScaffold(
                backgroundColor = Color.Transparent,
                modifier = Modifier.fillMaxSize(),
                bottomBar = {
                    // 底栏入口被全部隐藏时整条底栏不显示（仍可从动态页右上角进设置）。
                    AnimatedVisibility(
                        visible = showBottomNavigation && navigationType == MainNavigationType.BOTTOM_NAVIGATION
                    ) {
                        BottomNavigation(
                            currentPosition = pagerState.currentPage,
                            onChangePosition = {
                                coroutineScope.launch { pagerState.scrollToPage(it) }
                            },
                            onReselected = onReselected,
                            navigationItems = navigationItems,
                            themeColors = themeColors,
                        )
                    }
                }
            ) { paddingValues ->
                LazyLoadHorizontalPager(
                    contentPadding = paddingValues,
                    state = pagerState,
                    key = { navigationItems[it].id },
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.Top,
                    userScrollEnabled = false
                ) {
                    navigationItems[it].content()
                }
            }
        }
    }
    BackHandler(enabled = pagerState.currentPage != 0) {
        coroutineScope.launch {
            pagerState.scrollToPage(0)
        }
    }
}

