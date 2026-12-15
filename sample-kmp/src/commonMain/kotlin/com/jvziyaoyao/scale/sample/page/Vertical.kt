package com.jvziyaoyao.scale.sample.page

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.jvziyaoyao.scale.image.previewer.ImagePreviewer
import com.jvziyaoyao.scale.sample.base.BackHandler
import com.jvziyaoyao.scale.sample.ui.component.DetectScaleGridGesture
import com.jvziyaoyao.scale.sample.ui.component.ScaleGrid
import com.jvziyaoyao.scale.sample.ui.theme.Layout
import com.jvziyaoyao.scale.zoomable.pager.PagerGestureScope
import com.jvziyaoyao.scale.zoomable.previewer.VerticalDragType
import com.jvziyaoyao.scale.zoomable.previewer.TransformItemView
import com.jvziyaoyao.scale.zoomable.previewer.rememberPreviewerState
import com.jvziyaoyao.scale.zoomable.previewer.rememberTransformItemState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import kotlin.math.abs

private val verticalImageGroups: List<List<DrawableResource>> = listOf(
    sampleImageIds,
    sampleImageIds.reversed(),
    sampleImageIds.filterIndexed { index, _ -> index % 2 == 0 } +
            sampleImageIds.filterIndexed { index, _ -> index % 2 != 0 },
)

private const val SCALE_EPSILON = 0.0001F

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun VerticalBody() {
    val scope = rememberCoroutineScope()
    val groups = remember { verticalImageGroups }
    val groupTitles = remember(groups.size) { List(groups.size) { "Group ${it + 1}" } }

    val previewerStates = groups.mapIndexed { groupIndex, imageGroup ->
        rememberPreviewerState(
            scope = scope,
            verticalDragType = VerticalDragType.None,
            pageCount = { imageGroup.size },
            getKey = { it },
        )
    }

    var overlayVisible by rememberSaveable { mutableStateOf(false) }
    var pendingEnter by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val verticalPagerState = rememberPagerState(pageCount = { groups.size })

    val currentPage = verticalPagerState.currentPage
    val currentState = previewerStates[currentPage]

    suspend fun closeNotCurrentPreviewers() {
        previewerStates.forEachIndexed { index, state ->
            if (index == currentPage) return@forEachIndexed
            if (state.canClose) {
                state.close(exitTransition = ExitTransition.None)
            }
        }
    }

    suspend fun closeAllPreviewers() {
        closeNotCurrentPreviewers()
        if (currentState.canClose) {
            val closedByTransform = runCatching {
                currentState.exitTransform()
            }.isSuccess
            if (!closedByTransform && currentState.canClose) {
                currentState.close()
            }
        } else if (currentState.visible && !currentState.animating) {
            currentState.close()
        }
        pendingEnter = null
        overlayVisible = false
    }

    LaunchedEffect(overlayVisible, pendingEnter) {
        val enterTarget = pendingEnter ?: return@LaunchedEffect
        if (!overlayVisible) return@LaunchedEffect
        val (groupIndex, imageIndex) = enterTarget
        verticalPagerState.scrollToPage(groupIndex)
        val previewerState = previewerStates[groupIndex]
        if (previewerState.canOpen) {
            previewerState.enterTransform(imageIndex)
        } else if (previewerState.visible && !previewerState.animating) {
            previewerState.scrollToPage(imageIndex)
        }
        pendingEnter = null
    }

    if (overlayVisible) BackHandler {
        scope.launch {
            closeAllPreviewers()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val horizontal = maxWidth > maxHeight
        val lineCount = if (horizontal) 6 else 3

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(2F),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(text = "🎈 Vertical")
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = Layout.padding.pxxl,
                        end = Layout.padding.pxxl,
                        bottom = Layout.padding.pxxl,
                    )
                    .weight(8F)
            ) {
                LazyVerticalGrid(columns = GridCells.Fixed(lineCount)) {
                    groups.forEachIndexed { groupIndex, group ->
                        item(
                            key = "title-$groupIndex",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Text(
                                text = groupTitles[groupIndex],
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7F),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        top = if (groupIndex == 0) 0.dp else Layout.padding.pm,
                                        bottom = Layout.padding.ps
                                    )
                            )
                        }
                        itemsIndexed(
                            items = group,
                            key = { imageIndex, _ -> "$groupIndex-$imageIndex" }
                        ) { imageIndex, image ->
                            val needStart = imageIndex % lineCount != 0
                            val painter = painterResource(image)
                            val itemState = rememberTransformItemState(
                                intrinsicSize = painter.intrinsicSize
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1F)
                                    .padding(start = if (needStart) 2.dp else 0.dp, bottom = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                ScaleGrid(
                                    detectGesture = DetectScaleGridGesture(
                                        onPress = {
                                            pendingEnter = Pair(groupIndex, imageIndex)
                                            overlayVisible = true
                                        }
                                    )
                                ) {
                                    TransformItemView(
                                        key = imageIndex,
                                        itemState = itemState,
                                        transformState = previewerStates[groupIndex],
                                    ) {
                                        Image(
                                            modifier = Modifier.fillMaxSize(),
                                            painter = painter,
                                            contentScale = ContentScale.Crop,
                                            contentDescription = null,
                                        )
                                    }
                                }
                            }
                        }
                        item(
                            key = "space-$groupIndex",
                            span = { GridItemSpan(maxLineSpan) }
                        ) {
                            Spacer(modifier = Modifier.height(Layout.padding.pm))
                        }
                    }
                }
            }
        }

        if (overlayVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize(),
            ) {
                VerticalPager(
                    state = verticalPagerState,
                    modifier = Modifier.fillMaxSize(),
                    beyondViewportPageCount = 3,
                ) { groupIndex ->
                    val group = groups[groupIndex]
                    val previewerState = previewerStates[groupIndex]
                    LaunchedEffect(overlayVisible, pendingEnter, groupIndex) {
                        if (!overlayVisible || pendingEnter != null) {
                            return@LaunchedEffect
                        }
                        if (previewerState.canOpen) {
                            // 在页面已进入composition后再open，避免因未挂载导致的animating卡死。
                            previewerState.open(enterTransition = EnterTransition.None)
                        }
                    }
                    ImagePreviewer(
                        state = previewerState,
                        detectGesture = PagerGestureScope(
                            onTap = {
                                scope.launch {
                                    closeAllPreviewers()
                                }
                            }
                        ),
                        imageLoader = { imageIndex ->
                            val painter = painterResource(group[imageIndex])
                            Pair(painter, painter.intrinsicSize)
                        }
                    )
                }
            }
        }
    }
}
