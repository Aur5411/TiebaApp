package com.huanchengfly.tieba.post.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.LocalTextStyle
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.panpf.sketch.compose.AsyncImage
import com.github.panpf.sketch.request.DownloadRequest
import com.github.panpf.sketch.request.DownloadResult
import com.github.panpf.sketch.request.execute
import com.huanchengfly.tieba.post.R
import com.huanchengfly.tieba.post.arch.BaseComposeActivity.Companion.LocalWindowSizeClass
import com.huanchengfly.tieba.post.models.PhotoViewData
import com.huanchengfly.tieba.post.toastShort
import com.huanchengfly.tieba.post.ui.common.theme.compose.ExtendedTheme
import com.huanchengfly.tieba.post.ui.common.theme.compose.menuBackground
import com.huanchengfly.tieba.post.ui.common.windowsizeclass.WindowWidthSizeClass
import com.huanchengfly.tieba.post.ui.page.LocalNavigator
import com.huanchengfly.tieba.post.ui.page.destinations.UserProfilePageDestination
import com.huanchengfly.tieba.post.ui.page.destinations.WebViewPageDestination
import com.huanchengfly.tieba.post.ui.widgets.compose.EmoticonText
import com.huanchengfly.tieba.post.ui.widgets.compose.NetworkImage
import com.huanchengfly.tieba.post.ui.widgets.compose.VoicePlayer
import com.huanchengfly.tieba.post.ui.widgets.compose.rememberMenuState
import com.huanchengfly.tieba.post.utils.EmoticonManager
import com.huanchengfly.tieba.post.utils.EmoticonUtil.emoticonString
import com.huanchengfly.tieba.post.utils.ImageUtil
import com.huanchengfly.tieba.post.utils.appPreferences
import com.huanchengfly.tieba.post.utils.launchUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Stable
interface PbContentRender {
    @Composable
    fun Render()

    fun toAnnotationString(): AnnotatedString {
        return buildAnnotatedString {}
    }
}

/**
 * 当前帖子（楼层）里所有图片的地址，供「长按图片 -> 保存帖内全部图片」使用。
 *
 * 由渲染方（ThreadPage / SubPostsPage 等）provide；没有 provide 时回退为空列表，
 * 此时保存行为退化为只保存长按的那一张，不会出错。
 */
val LocalPostPicUrls = staticCompositionLocalOf<List<String>> { emptyList() }

@Stable
data class TextContentRender(
    val text: AnnotatedString
) : PbContentRender {
    constructor(text: String) : this(AnnotatedString(text))

    override fun toString(): String {
        return text.toString()
    }

    @Composable
    override fun Render() {
        PbContentText(
            text = text,
            fontSize = 15.sp,
            style = MaterialTheme.typography.body1,
            lineSpacing = 0.8.sp
        )
    }

    override fun toAnnotationString(): AnnotatedString {
        return text
    }

    operator fun plus(text: String): TextContentRender {
        return TextContentRender(this.text + AnnotatedString(text))
    }

    operator fun plus(text: AnnotatedString): TextContentRender {
        return TextContentRender(this.text + text)
    }

    companion object {
        fun MutableList<PbContentRender>.appendText(
            text: String
        ) {
            val lastRender = lastOrNull()
            if (lastRender is TextContentRender) {
                removeAt(lastIndex)
                add(lastRender + text)
            } else
                add(TextContentRender(text))
        }

        fun MutableList<PbContentRender>.appendText(
            text: AnnotatedString
        ) {
            val lastRender = lastOrNull()
            if (lastRender is TextContentRender) {
                removeAt(lastIndex)
                add(lastRender + text)
            } else
                add(TextContentRender(text))
        }
    }
}

@Stable
data class PicContentRender(
    val picUrl: String,
    val originUrl: String,
    val showOriginBtn: Boolean,
    val originSize: Int,
    val width: Int,
    val height: Int,
    val picId: String,
    val photoViewData: PhotoViewData? = null,
) : PbContentRender {
    @Composable
    override fun Render() {
        val widthFraction =
            if (LocalWindowSizeClass.current.widthSizeClass == WindowWidthSizeClass.Compact) 1f else 0.5f
        val context = LocalContext.current

        PictureWithLongClickMenu(
            render = this,
            modifier = Modifier
                .focusable()
                .clip(RoundedCornerShape(context.appPreferences.radius.dp))
                .fillMaxWidth(widthFraction)
                .aspectRatio(width * 1f / height),
        )
    }

    @Composable
    fun FullWidthRender() {
        val context = LocalContext.current
        PictureWithLongClickMenu(
            render = this,
            modifier = Modifier
                .focusable()
                .clip(RoundedCornerShape(context.appPreferences.radius.dp))
                .fillMaxWidth()
                .aspectRatio(
                    if (width > 0 && height > 0) width * 1f / height
                    else 1f
                ),
        )
    }

    override fun toString(): String {
        return "[图片]"
    }
}

/**
 * 帖子内图片 + 长按菜单：添加到表情 / 保存图片 / 保存为原图。
 *
 * 长按手势由 [NetworkImage] 的 onLongClick 触发（它内部已经接管了 pointerInput），
 * 这里只负责把 DropdownMenu 挂在图片上并处理三个动作。
 */
@Composable
private fun PictureWithLongClickMenu(
    render: PicContentRender,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val menuState = rememberMenuState()
    val postPicUrls = LocalPostPicUrls.current

    Box(modifier = modifier) {
        NetworkImage(
            imageUri = render.picUrl,
            contentDescription = stringResource(id = R.string.desc_image),
            modifier = Modifier.fillMaxWidth(),
            photoViewData = render.photoViewData,
            contentScale = ContentScale.Crop,
            onLongClick = { menuState.expanded = true }
        )

        DropdownMenu(
            expanded = menuState.expanded,
            onDismissRequest = { menuState.expanded = false },
            modifier = Modifier.background(ExtendedTheme.colors.menuBackground)
        ) {
            DropdownMenuItem(
                onClick = {
                    menuState.expanded = false
                    coroutineScope.launch {
                        val bitmap = loadBitmapFromUrl(context, render.picUrl)
                        val result =
                            bitmap?.let { EmoticonManager.addCollectedEmoticon(it) }
                        context.toastShort(
                            if (result != null) R.string.toast_add_to_emoticon_success
                            else R.string.toast_add_to_emoticon_failed
                        )
                    }
                }
            ) {
                Text(text = stringResource(id = R.string.menu_add_to_emoticon))
            }
            DropdownMenuItem(
                onClick = {
                    menuState.expanded = false
                    ImageUtil.download(context, render.picUrl)
                }
            ) {
                Text(text = stringResource(id = R.string.menu_save_picture))
            }
            if (render.originUrl.isNotBlank() && render.originUrl != render.picUrl) {
                DropdownMenuItem(
                    onClick = {
                        menuState.expanded = false
                        ImageUtil.download(context, render.originUrl.ifBlank { render.picUrl })
                    }
                ) {
                    Text(text = stringResource(id = R.string.menu_save_original_picture))
                }
            }
            // 保存整帖图片：独立菜单项，不再受设置开关控制，也不再改变上面两项的行为
            if (postPicUrls.size > 1) {
                DropdownMenuItem(
                    onClick = {
                        menuState.expanded = false
                        saveThreadPictures(context, postPicUrls)
                    }
                ) {
                    Text(text = stringResource(id = R.string.menu_save_thread_picture))
                }
            }
        }
    }
}

/**
 * 保存整帖图片：把当前帖子内所有图片（去重后）一起存下来。
 */
private fun saveThreadPictures(context: Context, postPicUrls: List<String>) {
    val urls = postPicUrls.distinct()
    if (urls.isEmpty()) return
    context.toastShort(context.getString(R.string.toast_saving_pictures, urls.size))
    ImageUtil.downloadAll(context, urls)
}

private suspend fun loadBitmapFromUrl(context: Context, url: String): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val result = DownloadRequest(context, url).execute()
            if (result is DownloadResult.Success) {
                result.data.data.newInputStream().use { inputStream ->
                    BitmapFactory.decodeStream(inputStream)
                }
            } else {
                null
            }
        }.getOrNull()
    }

@Stable
data class VoiceContentRender(
    val voiceMd5: String,
    val duration: Int
) : PbContentRender {
    @Composable
    override fun Render() {
        val voiceUrl = remember(voiceMd5) {
            "https://tiebac.baidu.com/c/p/voice?voice_md5=$voiceMd5&play_from=pb_voice_play"
        }
        VoicePlayer(url = voiceUrl, duration = duration)
    }

    override fun toString(): String {
        return "[语音]"
    }
}

@Stable
data class VideoContentRender(
    val videoUrl: String,
    val picUrl: String,
    val webUrl: String,
    val width: Int,
    val height: Int
) : PbContentRender {
    @Composable
    override fun Render() {
        val widthFraction =
            if (LocalWindowSizeClass.current.widthSizeClass == WindowWidthSizeClass.Compact) 1f else 0.5f
        val context = LocalContext.current
        val navigator = LocalNavigator.current

        if (picUrl.isNotBlank()) {
            val picModifier = Modifier
                .clip(RoundedCornerShape(context.appPreferences.radius.dp))
                .fillMaxWidth(widthFraction)
                .aspectRatio(width * 1f / height)

            if (videoUrl.isNotBlank()) {
                Box(
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                ) {
                    com.huanchengfly.tieba.post.ui.widgets.compose.VideoPlayer(
                        videoUrl = videoUrl,
                        thumbnailUrl = picUrl,
                        modifier = picModifier
                    )
                }
            } else {
                AsyncImage(
                    imageUri = picUrl,
                    contentDescription = stringResource(id = R.string.desc_video),
                    modifier = picModifier
                        .clickable {
                            navigator.navigate(
                                WebViewPageDestination(webUrl)
                            )
                        },
                    contentScale = ContentScale.Crop
                )
            }
        }
    }

    override fun toString(): String {
        return "[视频]"
    }
}

@Composable
fun PbContentText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    lineSpacing: TextUnit = 0.sp,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    emoticonSize: Float = 0.9f,
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    PbContentText(
        text = text.emoticonString,
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        lineSpacing = lineSpacing,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        emoticonSize = emoticonSize,
        inlineContent = emptyMap(),
        onTextLayout = onTextLayout,
        style = style
    )
}

@Composable
fun PicWaterfallContentRender(
    images: List<PicContentRender>,
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 8.dp,
) {
    if (images.isEmpty()) return

    val columns = when (LocalWindowSizeClass.current.widthSizeClass) {
        WindowWidthSizeClass.Compact -> 1
        WindowWidthSizeClass.Medium -> 2
        WindowWidthSizeClass.Expanded -> 3
        else -> 1
    }

    val columnGroups = remember(images, columns) {
        assignToColumns(images, columns)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing)
    ) {
        columnGroups.forEach { columnImages ->
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(verticalSpacing)
            ) {
                columnImages.forEach { image ->
                    image.FullWidthRender()
                }
            }
        }
    }
}

private fun assignToColumns(
    images: List<PicContentRender>,
    columns: Int,
): List<List<PicContentRender>> {
    if (columns <= 1) return listOf(images)
    val ratios = FloatArray(columns) { 0f }
    val result = MutableList(columns) { mutableListOf<PicContentRender>() }
    for (image in images) {
        val ratio = if (image.width > 0) image.height.toFloat() / image.width else 1f
        val idx = ratios.indices.minByOrNull { ratios[it] }!!
        result[idx].add(image)
        ratios[idx] += ratio
    }
    return result
}

@OptIn(ExperimentalMaterialApi::class)
@Composable
fun PbContentText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    lineSpacing: TextUnit = 0.sp,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    emoticonSize: Float = 0.9f,
    inlineContent: Map<String, InlineTextContent> = emptyMap(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    val context = LocalContext.current
    val navigator = LocalNavigator.current

    val layoutResult = remember { mutableStateOf<TextLayoutResult?>(null) }
    EmoticonText(
        text = text,
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                val change = awaitFirstDown()
                val annotation =
                    layoutResult.value?.getOffsetForPosition(change.position)?.let { offset ->
                        text.getStringAnnotations(start = offset, end = offset)
                            .firstOrNull { it.tag == "url" || it.tag == "user" }
                    }
                if (annotation != null) {
                    if (change.pressed != change.previousPressed) change.consume()
                    val up =
                        waitForUpOrCancellation()?.also { if (it.pressed != it.previousPressed) it.consume() }
                    if (up != null) {
                        when (annotation.tag) {
                            "url" -> {
                                val url = annotation.item
                                launchUrl(context, navigator, url)
                            }

                            "user" -> {
                                val uid = annotation.item.toLong()
                                navigator.navigate(UserProfilePageDestination(uid))
                            }
                        }
                    }
                }
            }
        },
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        lineSpacing = lineSpacing,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        emoticonSize = emoticonSize,
        inlineContent = inlineContent,
        onTextLayout = {
            layoutResult.value = it
            onTextLayout(it)
        },
        style = style
    )
}