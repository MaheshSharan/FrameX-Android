package com.framex.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.framex.app.R
import kotlin.math.roundToInt
import androidx.compose.runtime.key as identity

/** Padding around the drag handle; anything standing in for a handle needs the same to align. */
val DragHandlePadding = 8.dp

private val AutoScrollSpeed = 600.dp
private const val EDGE_ZONE_ITEM_SHARE = 0.75f
private const val NANOS_PER_SECOND = 1_000_000_000f

/**
 * Where the dragged row is, in the coordinates of the list's content. The row follows the finger
 * and auto-scroll through [move], and swaps places whenever it is over another slot.
 */
internal class ReorderState(
    private val slotPx: Float,
    private val minIndex: Int,
    private val itemCount: () -> Int,
    private val onMove: (from: Int, to: Int) -> Unit
) {
    var draggingKey by mutableStateOf<Any?>(null)
        private set
    var draggedTop by mutableFloatStateOf(0f)
        private set

    /** How far the finger itself has moved, which tells auto-scroll which edge is meant. */
    var travelled = 0f
        private set

    // Updated with each swap, so it never waits for the new list to be composed.
    private var index = 0

    fun start(key: Any, from: Int) {
        if (draggingKey != null || from < minIndex) return
        draggingKey = key
        index = from
        travelled = 0f
        draggedTop = from * slotPx
    }

    fun drag(delta: Float) {
        travelled += delta
        move(delta)
    }

    fun move(delta: Float) {
        val last = itemCount() - 1
        if (draggingKey == null || last < minIndex) return
        draggedTop = (draggedTop + delta).coerceIn(minIndex * slotPx, last * slotPx)
        val target = (draggedTop / slotPx).roundToInt().coerceIn(minIndex, last)
        if (target != index) {
            onMove(index, target)
            index = target
        }
    }

    fun end() {
        draggingKey = null
    }
}

/**
 * A scrolling column of fixed-height rows that are reordered by dragging a handle. Every row
 * stays composed, so a drag cannot be lost when a row leaves the screen; keep the list short.
 */
@Composable
fun <T> ReorderableList(
    items: List<T>,
    key: (T) -> Any,
    itemHeight: Dp,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    itemSpacing: Dp = 0.dp,
    minReorderIndex: Int = 0,
    itemContent: @Composable (item: T, dragHandleModifier: Modifier?, isDragging: Boolean) -> Unit
) {
    val density = LocalDensity.current
    // Rounded exactly as the layout rounds it, or positions drift by a pixel a row.
    val slotPx = with(density) { (itemHeight + itemSpacing).roundToPx() }.toFloat()
    val latestItems = rememberUpdatedState(items)
    val latestOnMove = rememberUpdatedState(onMove)
    val state = remember(slotPx, minReorderIndex) {
        ReorderState(slotPx, minReorderIndex, { latestItems.value.size }) { from, to ->
            latestOnMove.value(from, to)
        }
    }
    val scrollState = rememberScrollState()
    var viewportPx by remember { mutableIntStateOf(0) }

    AutoScroll(
        state = state,
        scroll = { scrollState.scrollBy(it) },
        // The bottom padding is covered by whatever floats over the list, so it is not an edge.
        rowTopOnScreen = { state.draggedTop + with(density) { contentPadding.calculateTopPadding().toPx() } - scrollState.value },
        visibleHeight = { viewportPx - with(density) { contentPadding.calculateBottomPadding().toPx() } },
        itemHeightPx = with(density) { itemHeight.toPx() }
    )

    Column(
        modifier = modifier
            .onSizeChanged { viewportPx = it.height }
            .verticalScroll(scrollState)
            .padding(contentPadding)
    ) {
        items.forEachIndexed { index, item ->
            val itemKey = key(item)
            identity(itemKey) {
                ReorderableRow(
                    state = state,
                    itemKey = itemKey,
                    index = index,
                    lastIndex = items.lastIndex,
                    minIndex = minReorderIndex,
                    slotPx = slotPx,
                    onMove = onMove,
                    modifier = Modifier.fillMaxWidth().height(itemHeight + itemSpacing).padding(bottom = itemSpacing)
                ) { handle, isDragging -> itemContent(item, handle, isDragging) }
            }
        }
    }
}

/** Scrolls while the dragged row is held near an edge, at the same speed on every screen. */
@Composable
private fun AutoScroll(
    state: ReorderState,
    scroll: suspend (Float) -> Float,
    rowTopOnScreen: () -> Float,
    visibleHeight: () -> Float,
    itemHeightPx: Float
) {
    val speed = with(LocalDensity.current) { AutoScrollSpeed.toPx() }
    // Lives only while a row is being dragged, and reads the latest geometry every frame.
    LaunchedEffect(state.draggingKey) {
        if (state.draggingKey == null) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val seconds = (now - last) / NANOS_PER_SECOND
            last = now
            val visible = visibleHeight()
            val zone = minOf(itemHeightPx * EDGE_ZONE_ITEM_SHARE, visible / 3f)
            val pull = edgePull(rowTopOnScreen() + itemHeightPx / 2f, visible, zone, state.travelled)
            if (pull != 0f) state.move(scroll(pull * speed * seconds))
        }
    }
}

/**
 * From -1 to 1: how hard the row's [center] pushes on an edge. A row only scrolls towards the
 * way the finger has moved, so grabbing one near an edge does not start scrolling.
 */
internal fun edgePull(center: Float, visible: Float, zone: Float, travelled: Float): Float = when {
    zone <= 0f -> 0f
    travelled < 0f && center < zone -> -((zone - center) / zone).coerceAtMost(1f)
    travelled > 0f && center > visible - zone -> ((center - visible + zone) / zone).coerceAtMost(1f)
    else -> 0f
}

@Composable
private fun ReorderableRow(
    state: ReorderState,
    itemKey: Any,
    index: Int,
    lastIndex: Int,
    minIndex: Int,
    slotPx: Float,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (dragHandleModifier: Modifier?, isDragging: Boolean) -> Unit
) {
    val isDragging = state.draggingKey == itemKey
    val latestIndex = rememberUpdatedState(index)
    // Neighbours glide to their new slot, and a released row settles into its own.
    val position = animateFloatAsState(
        targetValue = if (isDragging) state.draggedTop else index * slotPx,
        animationSpec = if (isDragging) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "rowPosition"
    )
    val scale by animateFloatAsState(
        targetValue = if (isDragging) 1.025f else 1.0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "reorderDragScale"
    )
    val elevation by animateDpAsState(
        targetValue = if (isDragging) 8.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "reorderDragElevation"
    )
    val handle = if (index >= minIndex) {
        // The gesture comes before the padding, so the padding is part of the touch target.
        Modifier
            .pointerInput(state, itemKey) {
                detectDragGestures(
                    onDragStart = { state.start(itemKey, latestIndex.value) },
                    onDragEnd = { state.end() },
                    onDragCancel = { state.end() },
                    onDrag = { change, amount ->
                        change.consume()
                        state.drag(amount.y)
                    }
                )
            }
            .padding(DragHandlePadding)
    } else {
        null
    }
    val moveUp = stringResource(R.string.action_move_up)
    val moveDown = stringResource(R.string.action_move_down)

    Box(
        modifier = modifier
            .graphicsLayer {
                // Measured from the slot this row is composed in, so a late list cannot jump it.
                val top = if (state.draggingKey == itemKey) state.draggedTop else position.value
                translationY = top - index * slotPx
                scaleX = scale
                scaleY = scale
                shadowElevation = elevation.toPx()
            }
            .zIndex(if (isDragging) 2f else 0f)
            .semantics {
                val actions = mutableListOf<CustomAccessibilityAction>()
                if (index > minIndex) actions.add(CustomAccessibilityAction(moveUp) { onMove(index, index - 1); true })
                if (index in minIndex until lastIndex) {
                    actions.add(CustomAccessibilityAction(moveDown) { onMove(index, index + 1); true })
                }
                if (actions.isNotEmpty()) customActions = actions
            }
    ) {
        content(handle, isDragging)
    }
}
