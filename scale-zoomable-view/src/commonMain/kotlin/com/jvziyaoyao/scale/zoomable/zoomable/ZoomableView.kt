package com.jvziyaoyao.scale.zoomable.zoomable

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateRotation
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.input.pointer.isOutOfBounds
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.absoluteValue

/**
 * @program: ImageViewer
 *
 * @description:
 *
 * @author: JVZIYAOYAO
 *
 * @create: 2023-11-24 10:15
 **/

/**
 * ZoomableView手势对象
 *
 * @property onTap 点击事件
 * @property onDoubleTap 双击事件
 * @property onLongPress 长按事件
 */
class ZoomableGestureScope(
    var onTap: (Offset) -> Unit = {},
    var onDoubleTap: (Offset) -> Unit = {},
    var onLongPress: (Offset) -> Unit = {},
)

/**
 * 支持对Composable就行手势缩放的组件
 *
 * @param modifier 图层修饰
 * @param boundClip 是否限制显示范围
 * @param state ZoomableView的状态与控制对象
 * @param detectGesture 组件手势回调
 * @param content 用于进行手势缩放的显示内容
 */
@Composable
fun ZoomableView(
    modifier: Modifier = Modifier,
    boundClip: Boolean = true,
    state: ZoomableViewState,
    detectGesture: ZoomableGestureScope = ZoomableGestureScope(),
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val currentDetectGesture by rememberUpdatedState(detectGesture)
    state.apply {
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .graphicsLayer {
                    clip = boundClip
                }
                .pointerInput(state) {
                    detectTransformGestures(
                        onTap = { currentDetectGesture.onTap(it) },
                        onDoubleTap = { currentDetectGesture.onDoubleTap(it) },
                        onLongPress = { currentDetectGesture.onLongPress(it) },
                        gestureStart = {
                            onGestureStart(scope)
                        },
                        gestureEnd = { transformOnly ->
                            onGestureEnd(scope, transformOnly)
                        },
                        onGesture = { center, pan, zoom, rotate, event ->
                            onGesture(scope, center, pan, zoom, rotate, event)
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            // 确保在不指定容器大小的情况下充满外部容器大小
            density.apply {
                updateContainerSize(
                    Size(
                        width = maxWidth.toPx(),
                        height = maxHeight.toPx(),
                    )
                )
            }

            Box(
                modifier = Modifier
                    .graphicsLayer {
                        transformOrigin = TransformOrigin.Center
                        scaleX = scale.value
                        scaleY = scale.value
                        translationX = offsetX.value
                        translationY = offsetY.value
                        rotationZ = rotation.value
                    }
                    .width(density.run { displayWidth.toDp() })
                    .height(density.run { displayHeight.toDp() })
            ) {
                content()
            }
        }
    }
}

/**
 * 判断手势移动是否已经到达边缘
 *
 * @param pan 手势移动的距离
 * @param offset 当前偏移量
 * @param bound 限制位移的范围
 * @return 是否到底边缘
 */
internal fun reachSide(pan: Float, offset: Float, bound: Pair<Float, Float>): Boolean {
    val reachRightSide = offset <= bound.first
    val reachLeftSide = offset >= bound.second
    return !(reachLeftSide && pan > 0)
            && !(reachRightSide && pan < 0)
            && !(reachLeftSide && reachRightSide)
}

/**
 * 把位移限制在边界内
 *
 * @param offset 偏移量
 * @param bound 限制位移的范围
 * @return
 */
fun limitToBound(offset: Float, bound: Pair<Float, Float>): Float {
    return when {
        offset <= bound.first -> {
            bound.first
        }

        offset > bound.second -> {
            bound.second
        }

        else -> {
            offset
        }
    }
}

/**
 * 判断位移是否在边界内
 */
fun inBound(offset: Float, bound: Pair<Float, Float>): Boolean {
    return if (offset > 0) {
        offset < bound.second
    } else if (offset < 0) {
        offset > bound.first
    } else {
        true
    }
}

/**
 * 获取移动边界
 */
fun getBound(scale: Float, bw: Float, dw: Float): Pair<Float, Float> {
    val rw = scale.times(dw)
    val bound = if (rw > bw) {
        var xb = (rw - bw).div(2)
        if (xb < 0) xb = 0F
        xb
    } else {
        0F
    }
    return Pair(-bound, bound)
}

/**
 * 让后一个数与前一个数的符号保持一致
 * @param a Float
 * @param b Float
 * @return Float
 */
fun sameDirection(a: Float, b: Float): Float {
    return if (a > 0) {
        if (b < 0) {
            b.absoluteValue
        } else {
            b
        }
    } else {
        if (b > 0) {
            -b
        } else {
            b
        }
    }
}

/**
 * 重写事件监听方法
 */
suspend fun PointerInputScope.detectTransformGestures(
    panZoomLock: Boolean = false,
    gestureStart: () -> Unit = {},
    gestureEnd: (Boolean) -> Unit = {},
    onTap: (Offset) -> Unit = {},
    onDoubleTap: (Offset) -> Unit = {},
    onGesture: (centroid: Offset, pan: Offset, zoom: Float, rotation: Float, event: PointerEvent) -> Boolean,
) {
    detectTransformGestures(
        panZoomLock = panZoomLock,
        gestureStart = gestureStart,
        gestureEnd = gestureEnd,
        onTap = onTap,
        onDoubleTap = onDoubleTap,
        onLongPress = null,
        onGesture = onGesture,
    )
}

/**
 * 重写事件监听方法（统一处理点击、双击、长按与缩放拖拽手势）
 */
suspend fun PointerInputScope.detectTransformGestures(
    panZoomLock: Boolean = false,
    gestureStart: () -> Unit = {},
    gestureEnd: (Boolean) -> Unit = {},
    onTap: (Offset) -> Unit = {},
    onDoubleTap: (Offset) -> Unit = {},
    onLongPress: ((Offset) -> Unit)? = null,
    onGesture: (centroid: Offset, pan: Offset, zoom: Float, rotation: Float, event: PointerEvent) -> Boolean,
) = coroutineScope {
    var pendingTapJob: Job? = null
    var lastTapUpTime = 0L
    var lastTapUpPosition: Offset? = null

    fun clearPendingTap() {
        pendingTapJob?.cancel()
        pendingTapJob = null
        lastTapUpTime = 0L
        lastTapUpPosition = null
    }

    awaitEachGesture {
        var rotation = 0f
        var zoom = 1f
        var pan = Offset.Zero
        var pastTouchSlop = false
        val touchSlop = viewConfiguration.touchSlop
        val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
        val doubleTapMinTime = viewConfiguration.doubleTapMinTimeMillis
        val longPressTimeout = viewConfiguration.longPressTimeoutMillis
        // 允许双击两次落点有一定偏移（参考 Android doubleTapSlop，取 4 * touchSlop）
        val doubleTapSlop = touchSlop * 4f
        var lockedToPanZoom = false

        val firstDown = awaitFirstDown(requireUnconsumed = false)
        val downTime = firstDown.uptimeMillis
        val downPosition = firstDown.position
        val isPotentialSecondTap = pendingTapJob?.isActive == true &&
            lastTapUpPosition != null &&
            (downTime - lastTapUpTime) in doubleTapMinTime..doubleTapTimeout &&
            (downPosition - lastTapUpPosition!!).getDistance() <= doubleTapSlop

        // 任何新的按下都先取消上一次挂起的延迟单击，避免拖拽/缩放/双击中途误触发 onTap
        pendingTapJob?.cancel()
        pendingTapJob = null
        if (!isPotentialSecondTap) {
            lastTapUpTime = 0L
            lastTapUpPosition = null
        }

        var maxPointerCount = 1
        var anyCanceled = firstDown.isConsumed
        var movedOutOfBounds = false
        var longPressTriggered = false
        var releasedChange: PointerInputChange? = null

        val longPressJob: Job? = if (onLongPress != null && !anyCanceled) {
            launch {
                delay(longPressTimeout)
                if (!pastTouchSlop && !anyCanceled && !movedOutOfBounds && maxPointerCount == 1) {
                    longPressTriggered = true
                    clearPendingTap()
                    onLongPress(downPosition)
                }
            }
        } else null

        // 这里开始事件
        gestureStart()
        try {
            do {
                val event = awaitPointerEvent()
                if (event.changes.size > maxPointerCount) {
                    maxPointerCount = event.changes.size
                    if (maxPointerCount > 1) {
                        longPressJob?.cancel()
                    }
                }
                val canceled = event.changes.fastAny { it.isConsumed }
                if (canceled) {
                    anyCanceled = true
                    longPressJob?.cancel()
                }
                if (!pastTouchSlop && event.changes.fastAny { it.isOutOfBounds(size, extendedTouchPadding) }) {
                    movedOutOfBounds = true
                    longPressJob?.cancel()
                }
                if (event.type == PointerEventType.Release && event.changes.isNotEmpty()) {
                    releasedChange = event.changes.firstOrNull { it.id == firstDown.id } ?: event.changes.first()
                }
                if (longPressTriggered) {
                    event.changes.forEach { it.consume() }
                }
                if (!canceled && !longPressTriggered) {
                    val zoomChange = event.calculateZoom()
                    val rotationChange = event.calculateRotation()
                    val panChange = event.calculatePan()

                    if (!pastTouchSlop) {
                        zoom *= zoomChange
                        rotation += rotationChange
                        pan += panChange

                        val centroidSize = event.calculateCentroidSize(useCurrent = false)
                        val zoomMotion = abs(1 - zoom) * centroidSize
                        val rotationMotion = abs(rotation * PI.toFloat() * centroidSize / 180f)
                        val panMotion = pan.getDistance()
                        val pointerDrift = event.changes.firstOrNull { it.id == firstDown.id }
                            ?.let { (it.position - downPosition).getDistance() } ?: 0f

                        if (zoomMotion > touchSlop ||
                            rotationMotion > touchSlop ||
                            panMotion > touchSlop ||
                            pointerDrift > touchSlop
                        ) {
                            pastTouchSlop = true
                            longPressJob?.cancel()
                            lockedToPanZoom = panZoomLock && rotationMotion < touchSlop
                        }
                    }
                    if (pastTouchSlop) {
                        val centroid = event.calculateCentroid(useCurrent = false)
                        val effectiveRotation = if (lockedToPanZoom) 0f else rotationChange
                        if (effectiveRotation != 0f ||
                            zoomChange != 1f ||
                            panChange != Offset.Zero
                        ) {
                            if (!onGesture(
                                    centroid,
                                    panChange,
                                    zoomChange,
                                    effectiveRotation,
                                    event
                                )
                            ) break
                        }
                    }
                }
            } while ((longPressTriggered || !canceled) && event.changes.fastAny { it.pressed })
        } finally {
            longPressJob?.cancel()
        }

        val isValidTap = !pastTouchSlop &&
            !anyCanceled &&
            !movedOutOfBounds &&
            !longPressTriggered &&
            maxPointerCount == 1 &&
            releasedChange != null

        if (isValidTap) {
            val upChange = releasedChange!!
            val upPosition = upChange.position
            val upTime = upChange.uptimeMillis
            if (isPotentialSecondTap) {
                clearPendingTap()
                onDoubleTap(upPosition)
            } else {
                lastTapUpTime = upTime
                lastTapUpPosition = upPosition
                pendingTapJob = launch {
                    delay(doubleTapTimeout)
                    lastTapUpTime = 0L
                    lastTapUpPosition = null
                    pendingTapJob = null
                    onTap(upPosition)
                }
            }
        } else {
            clearPendingTap()
        }

        // 这里是事件结束
        gestureEnd(pastTouchSlop)
    }
}