package com.huanchengfly.tieba.post.ui.widgets.compose

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.huanchengfly.tieba.post.R

/**
 * 统一的未登录提示页。
 *
 * 与首页「关注」空态（HomePage.EmptyScreen 的未登录分支）完全一致：
 * 宇航员 Lottie + 「你还未登录」+ 说明文字 + 「去登录」按钮。
 *
 * 消息页、私信页等需要登录的入口统一走这里，避免各处自绘导致提示样式不一致。
 */
@Composable
fun LoginTipScreen(
    onLogin: () -> Unit,
    modifier: Modifier = Modifier,
    message: String = stringResource(id = R.string.message_not_logged_in),
) {
    TipScreen(
        title = {
            Text(text = stringResource(id = R.string.title_empty_login))
        },
        modifier = modifier,
        image = {
            val composition by rememberLottieComposition(
                LottieCompositionSpec.RawRes(R.raw.lottie_astronaut)
            )
            LottieAnimation(
                composition = composition,
                iterations = LottieConstants.IterateForever,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(2f)
            )
        },
        message = {
            Text(text = message)
        },
        actions = {
            Button(
                onClick = onLogin,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = stringResource(id = R.string.button_login))
            }
        },
    )
}
