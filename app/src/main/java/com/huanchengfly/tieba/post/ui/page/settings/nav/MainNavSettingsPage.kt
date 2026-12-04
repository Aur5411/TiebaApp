package com.huanchengfly.tieba.post.ui.page.settings.nav

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.dataStore
import com.huanchengfly.tieba.post.rememberPreferenceAsState
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.widgets.compose.BackNavigationIcon
import com.huanchengfly.tieba.post.ui.widgets.compose.MyScaffold
import com.huanchengfly.tieba.post.ui.widgets.compose.TitleCentredToolbar
import com.huanchengfly.tieba.post.utils.MainNavUtil
import com.ramcosta.composedestinations.annotation.Destination
import com.ramcosta.composedestinations.navigation.DestinationsNavigator
import kotlinx.coroutines.launch

/**
 * 底部导航与动态页页签的显示 / 排序设置。
 *
 * 底部导航「显示哪几项」与「先后顺序」共用 main_nav_order 一个偏好：
 * 勾选即出现在已显示列表里，列表顺序就是底栏顺序，全部取消勾选就是全部隐藏
 * （此时只剩动态页，仍可从它右上角的个人入口进设置）。
 */
@Destination
@Composable
fun MainNavSettingsPage(
    navigator: DestinationsNavigator
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainNavOrderKey = remember { stringPreferencesKey(MainNavUtil.KEY_ORDER) }
    val mainNavHiddenKey = remember { stringPreferencesKey(MainNavUtil.KEY_HIDDEN) }

    // 老数据迁移只做一次，放在进页面时执行，避免用户在这里改了显示状态又被旧值覆盖。
    LaunchedEffect(null) {
        MainNavUtil.migrateIfNeeded(context.dataStore)
    }

    val orderRaw by rememberPreferenceAsState(
        key = mainNavOrderKey,
        defaultValue = MainNavUtil.DEFAULT_ORDER
    )
    val hiddenRaw by rememberPreferenceAsState(
        key = mainNavHiddenKey,
        defaultValue = ""
    )
    // 顺序永远是四项齐全的完整排列，隐藏状态单独存，两者互不覆盖。
    val order = remember(orderRaw) { MainNavUtil.normalize(orderRaw) }
    val hidden = remember(hiddenRaw) { MainNavUtil.parseHidden(hiddenRaw) }

    // 本地副本用于「上移 / 下移」，改完立刻回写偏好，避免拖动时列表抖动。
    var localOrder by remember(order) { mutableStateOf(order) }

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
    val homeRefreshFab by rememberPreferenceAsState(
        key = booleanPreferencesKey("home_refresh_fab"),
        defaultValue = false
    )

    fun saveOrder(ids: List<String>) {
        localOrder = ids
        // 顺序永远写完整四项，隐藏状态由 main_nav_hidden 单独管，互不影响。
        scope.launch {
            context.dataStore.edit { it[mainNavOrderKey] = MainNavUtil.serialize(MainNavUtil.normalize(MainNavUtil.serialize(ids))) }
        }
    }

    fun setHidden(id: String, hide: Boolean) {
        val next = if (hide) (hidden + id).distinct() else hidden - id
        scope.launch {
            context.dataStore.edit { it[mainNavHiddenKey] = MainNavUtil.serialize(next) }
        }
    }

    MyScaffold(
        backgroundColor = Color.Transparent,
        topBar = {
            TitleCentredToolbar(
                title = {
                    Text(
                        text = stringResource(id = R.string.title_settings_main_nav),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.h6
                    )
                },
                navigationIcon = {
                    BackNavigationIcon(onBackPressed = { navigator.navigateUp() })
                }
            )
        },
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(id = R.string.summary_settings_main_nav),
                style = MaterialTheme.typography.caption,
                color = ExtendedTheme.colors.textSecondary
            )

            // 四个入口永远都在这个列表里：上下箭头改顺序，右侧开关只管显示/隐藏。
            // 两者分开存，所以隐藏再打开不会打乱之前排好的顺序。
            localOrder.forEachIndexed { index, id ->
                NavOrderRow(
                    title = stringResource(id = MainNavUtil.titleRes(id)),
                    position = index,
                    total = localOrder.size,
                    shown = id !in hidden,
                    onMoveUp = {
                        saveOrder(MainNavUtil.move(localOrder, index, index - 1))
                    },
                    onMoveDown = {
                        saveOrder(MainNavUtil.move(localOrder, index, index + 1))
                    },
                    onShownChange = { checked -> setHidden(id, !checked) },
                )
            }

            if (hidden.size >= MainNavUtil.ALL_IDS.size) {
                Text(
                    text = stringResource(id = R.string.tip_settings_main_nav_empty),
                    style = MaterialTheme.typography.caption,
                    color = ExtendedTheme.colors.textSecondary
                )
            }

            SectionHeader(text = stringResource(id = R.string.title_settings_explore_tabs))
            Text(
                text = stringResource(id = R.string.summary_settings_explore_tabs),
                style = MaterialTheme.typography.caption,
                color = ExtendedTheme.colors.textSecondary
            )
            NavToggleRow(
                title = stringResource(id = R.string.title_personalized),
                checked = !hidePersonalized
            ) { checked ->
                scope.launch {
                    context.dataStore.edit { it[booleanPreferencesKey("hide_explore_personalized")] = !checked }
                }
            }
            NavToggleRow(
                title = stringResource(id = R.string.title_concern),
                checked = !hideConcern
            ) { checked ->
                scope.launch {
                    context.dataStore.edit { it[booleanPreferencesKey("hide_explore_concern")] = !checked }
                }
            }
            NavToggleRow(
                title = stringResource(id = R.string.title_search_user),
                checked = !hideSearchUser
            ) { checked ->
                scope.launch {
                    context.dataStore.edit { it[booleanPreferencesKey("hide_explore_search_user")] = !checked }
                }
            }

            SectionHeader(text = stringResource(id = R.string.title_settings_home_refresh_fab))
            NavToggleRow(
                title = stringResource(id = R.string.summary_settings_home_refresh_fab),
                checked = homeRefreshFab
            ) { checked ->
                scope.launch {
                    context.dataStore.edit { it[booleanPreferencesKey("home_refresh_fab")] = checked }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.subtitle2,
        fontWeight = FontWeight.Bold,
        color = ExtendedTheme.colors.text,
        modifier = Modifier.padding(top = 16.dp),
    )
}

@Composable
private fun NavOrderRow(
    title: String,
    position: Int,
    total: Int,
    shown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onShownChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ExtendedTheme.colors.chip, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.body1)
            Text(
                text = stringResource(id = R.string.summary_settings_main_nav_position, position + 1),
                style = MaterialTheme.typography.caption,
                color = ExtendedTheme.colors.textSecondary
            )
        }
        IconButton(onClick = onMoveUp, enabled = position > 0) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = stringResource(id = R.string.summary_settings_main_nav_move_up),
                modifier = Modifier.size(24.dp)
            )
        }
        IconButton(onClick = onMoveDown, enabled = position < total - 1) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(id = R.string.summary_settings_main_nav_move_down),
                modifier = Modifier.size(24.dp)
            )
        }
        Switch(checked = shown, onCheckedChange = onShownChange)
    }
}

@Composable
private fun NavToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.body1,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
