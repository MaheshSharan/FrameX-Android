package com.framex.app.overlay

import androidx.compose.runtime.LaunchedEffect
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.foundation.layout.*
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.framex.app.ui.theme.FrameXTheme
import com.framex.app.gaming.LogStatus
import com.framex.app.gaming.SystemAuditLogRepository
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OverlayManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: com.framex.app.repository.SettingsRepository,
    private val metricsEngine: com.framex.app.metrics.MetricsEngine,
    private val auditLogRepository: SystemAuditLogRepository
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private var composeView: ComposeView? = null
    private var overlayLifecycleOwner: OverlayLifecycleOwner? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var dragAccumulatorX = 0f
    private var dragAccumulatorY = 0f

    // Single source of truth for "is the overlay currently drawn on screen", independent of
    // whether OverlayService/its foreground notification is alive. The notification action
    // receiver observes this to decide which action set to render (Start vs Stop).
    private val _isOverlayCollapsed = MutableStateFlow(false)
    private val _isOverlayVisible = MutableStateFlow(false)
    val isOverlayVisible: StateFlow<Boolean> = _isOverlayVisible.asStateFlow()

    private val _isTemporarilyHidden = MutableStateFlow(false)
    val isTemporarilyHidden: StateFlow<Boolean> = _isTemporarilyHidden.asStateFlow()

    fun onScreenOff() {
        overlayLifecycleOwner?.pause()
    }

    fun onScreenOn() {
        if (composeView != null && !_isTemporarilyHidden.value) {
            overlayLifecycleOwner?.resume()
        }
    }

    fun showOverlay() {
        FrameXLog.d("Attempting to show overlay...")
        if (composeView != null) {
            if (_isTemporarilyHidden.value) restoreTemporarilyHiddenOverlay()
            else FrameXLog.d("Overlay already exists, returning.")
            return
        }

        dragAccumulatorX = 0f
        dragAccumulatorY = 0f
        metricsEngine.resetSessionTimer()

        val view = ComposeView(context).apply { setContent { FrameXTheme { OverlayWindowContent() } } }
        composeView = view
        attachLifecycleOwner(view)
        view.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            clampToScreen(right - left, bottom - top, oldRight - oldLeft, oldBottom - oldTop)
        }

        val params = createWindowParams()
        windowParams = params
        try {
            windowManager.addView(view, params)
            _isOverlayVisible.value = true
            metricsEngine.setOverlayActive(true)
            auditLogRepository.addLog("Overlay: Visible", "Mode: ${settingsRepository.overlayMode.value}, modules=${settingsRepository.enabledModules.value.size}", LogStatus.SUCCESS)
            FrameXLog.d("Overlay successfully added to WindowManager.")
        } catch (e: Exception) {
            auditLogRepository.addLog("Overlay: Error", e.message ?: "Failed to add overlay", LogStatus.FAILED)
            FrameXLog.e("Failed to add overlay to WindowManager: ${e.message}", e)
            discardFailedOverlay()
        }
    }

    @Composable
    private fun OverlayWindowContent() {
        val mode by settingsRepository.overlayMode.collectAsStateWithLifecycle()
        val enabledModules by settingsRepository.enabledModules.collectAsStateWithLifecycle()
        val enabledModuleIcons by settingsRepository.enabledModuleIcons.collectAsStateWithLifecycle()
        val cpuHotWarningEnabled by settingsRepository.cpuHotWarningEnabled.collectAsStateWithLifecycle()
        val moduleOrder by settingsRepository.moduleOrder.collectAsStateWithLifecycle()
        val opacity by settingsRepository.overlayOpacity.collectAsStateWithLifecycle()
        val textSize by settingsRepository.overlayTextSize.collectAsStateWithLifecycle()
        val overlayScale by settingsRepository.overlayScale.collectAsStateWithLifecycle()
        val useMonospace by settingsRepository.overlayUseMonospace.collectAsStateWithLifecycle()
        val colorIndex by settingsRepository.overlayColorIndex.collectAsStateWithLifecycle()
        val bgColorIndex by settingsRepository.overlayBgColorIndex.collectAsStateWithLifecycle()
        val borderColorIndex by settingsRepository.overlayBorderColorIndex.collectAsStateWithLifecycle()
        val textColorIndex by settingsRepository.overlayTextColorIndex.collectAsStateWithLifecycle()
        val tapToCollapse by settingsRepository.overlayTapToCollapse.collectAsStateWithLifecycle()
        val longPressSwitch by settingsRepository.overlayLongPressSwitch.collectAsStateWithLifecycle()
        val collapsedByTap by _isOverlayCollapsed.collectAsStateWithLifecycle()
        // A locked tap must not strand the overlay in its collapsed pill.
        val isCollapsed = collapsedByTap && tapToCollapse
        // Battery saver reads less while only the collapsed pill is showing.
        LaunchedEffect(isCollapsed) { metricsEngine.setOverlayCollapsed(isCollapsed) }
        val fpsHistory by metricsEngine.fpsHistory.collectAsStateWithLifecycle()
        // Sampled on a timer instead of collected, so a 1 Hz metrics change does not recompose
        // the overlay faster than it can be read; the collapsed pill refreshes more slowly.
        val metricsState by produceState(
            initialValue = metricsEngine.metricsState.value,
            isCollapsed
        ) {
            while (true) {
                value = metricsEngine.metricsState.value
                delay(if (isCollapsed) COLLAPSED_REFRESH_MS else EXPANDED_REFRESH_MS)
            }
        }

        OverlayContent(
            mode = mode,
            enabledModules = enabledModules,
            enabledModuleIcons = enabledModuleIcons,
            cpuHotWarningEnabled = cpuHotWarningEnabled,
            moduleOrder = moduleOrder,
            opacity = opacity,
            textSize = textSize,
            overlayScale = overlayScale,
            useMonospace = useMonospace,
            colorIndex = colorIndex,
            bgColorIndex = bgColorIndex,
            borderColorIndex = borderColorIndex,
            textColorIndex = textColorIndex,
            metricsState = metricsState,
            fpsHistory = fpsHistory,
            isCollapsed = isCollapsed,
            onToggleCollapse = { _isOverlayCollapsed.value = !_isOverlayCollapsed.value },
            onDrag = ::dragBy,
            onDragEnd = ::persistPosition,
            onModeToggle = ::cycleMode,
            tapToCollapse = tapToCollapse,
            longPressSwitch = longPressSwitch
        )
    }

    /** Moves the window by whole pixels, carrying the sub-pixel remainder to the next event. */
    private fun dragBy(dx: Float, dy: Float) {
        val params = windowParams ?: return
        dragAccumulatorX += dx
        dragAccumulatorY += dy
        val moveX = dragAccumulatorX.toInt()
        val moveY = dragAccumulatorY.toInt()
        if (moveX == 0 && moveY == 0) return
        dragAccumulatorX -= moveX
        dragAccumulatorY -= moveY
        val screenSize = getScreenSize()
        val viewWidth = composeView?.width ?: 0
        val viewHeight = composeView?.height ?: 0
        params.x = (params.x + moveX).coerceIn(0, (screenSize.x - viewWidth).coerceAtLeast(0))
        params.y = (params.y + moveY).coerceIn(0, (screenSize.y - viewHeight).coerceAtLeast(0))
        composeView?.let { windowManager.updateViewLayout(it, params) }
    }

    private fun persistPosition() {
        dragAccumulatorX = 0f
        dragAccumulatorY = 0f
        val params = windowParams ?: return
        val isLandscape = isLandscapeNow()
        settingsRepository.setOverlayPosition(isLandscape, params.x, params.y)
        auditLogRepository.addLog("Overlay: Position Updated", "x=${params.x}, y=${params.y} (landscape=$isLandscape)", LogStatus.INFO)
    }

    /** Long-press cycles Compact → Minimal → Expanded without leaving the game. */
    private fun cycleMode() {
        val modes = listOf("Compact", "Minimal", "Expanded")
        val current = settingsRepository.overlayMode.value
        val next = modes[(modes.indexOf(current) + 1) % modes.size]
        settingsRepository.setOverlayMode(next)
        auditLogRepository.addLog("Overlay: Mode Cycled", "$current -> $next", LogStatus.INFO)
    }

    private fun attachLifecycleOwner(view: ComposeView) {
        val owner = OverlayLifecycleOwner()
        overlayLifecycleOwner = owner
        owner.performRestore(null)
        owner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        view.setViewTreeLifecycleOwner(owner)
        view.setViewTreeSavedStateRegistryOwner(owner)
        view.setViewTreeViewModelStoreOwner(owner)
        // Explicitly transparent so the window's RGBA_8888 pixel format can show through.
        // Without this, the View default background can block alpha compositing on some ROMs.
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        owner.handleLifecycleEvent(Lifecycle.Event.ON_START)
        owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    /** Keeps the window on screen when its own size changes, for example on a mode switch. */
    private fun clampToScreen(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        if (width <= 0 || height <= 0 || (width == oldWidth && height == oldHeight)) return
        val params = windowParams ?: return
        val screenSize = getScreenSize()
        val clampedX = params.x.coerceIn(0, (screenSize.x - width).coerceAtLeast(0))
        val clampedY = params.y.coerceIn(0, (screenSize.y - height).coerceAtLeast(0))
        if (clampedX == params.x && clampedY == params.y) return
        params.x = clampedX
        params.y = clampedY
        val view = composeView ?: return
        try {
            windowManager.updateViewLayout(view, params)
        } catch (e: Exception) {
            FrameXLog.e("Failed to update window layout bounds", e)
        }
    }

    private fun createWindowParams(): WindowManager.LayoutParams {
        val (savedX, savedY) = settingsRepository.getOverlayPosition(isLandscapeNow())
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            android.graphics.PixelFormat.RGBA_8888
        ).apply {
            // The drag uses physical x values, so the anchor is physical too, in every language.
            gravity = Gravity.TOP or Gravity.LEFT
            x = savedX
            y = savedY
        }
    }

    private fun isLandscapeNow(): Boolean =
        context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    /**
     * Temporarily removes only the WindowManager view while keeping service, metrics, and wake
     * lock alive so restoring does not reset the session.
     */
    fun temporarilyHideOverlay() {
        val view = composeView ?: return
        if (_isTemporarilyHidden.value) return
        try {
            windowManager.removeView(view)
            overlayLifecycleOwner?.pause()
            _isTemporarilyHidden.value = true
            metricsEngine.setOverlayHidden(true)
            _isOverlayVisible.value = false
            auditLogRepository.addLog("Overlay: Temporarily Hidden", "Sampling service remains active", LogStatus.INFO)
        } catch (e: Exception) {
            FrameXLog.e("Failed to temporarily hide overlay", e)
        }
    }

    /** Reattaches the retained view without resetting metrics or the session timer. */
    fun restoreTemporarilyHiddenOverlay() {
        val view = composeView ?: return
        if (!_isTemporarilyHidden.value) return
        val params = windowParams ?: return
        try {
            windowManager.addView(view, params)
            overlayLifecycleOwner?.resume()
            _isTemporarilyHidden.value = false
            metricsEngine.setOverlayHidden(false)
            _isOverlayVisible.value = true
            auditLogRepository.addLog("Overlay: Restored", "Existing sampling session retained", LogStatus.SUCCESS)
        } catch (e: Exception) {
            FrameXLog.e("Failed to restore temporarily hidden overlay", e)
        }
    }

    fun hideOverlay() {
        composeView?.let {
            if (!_isTemporarilyHidden.value) {
                runCatching { windowManager.removeView(it) }
                    .onFailure { err -> FrameXLog.w("Overlay view was already detached", err) }
            }
            overlayLifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            composeView = null
            overlayLifecycleOwner = null
            windowParams = null
        }
        dragAccumulatorX = 0f
        dragAccumulatorY = 0f
        _isOverlayVisible.value = false
        _isTemporarilyHidden.value = false
        metricsEngine.setOverlayHidden(false)
        metricsEngine.setOverlayActive(false)
        auditLogRepository.addLog("Overlay: Hidden", "Overlay removed from WindowManager", LogStatus.INFO)
        metricsEngine.resetSessionTimer()
    }

    /** A view that never attached would block every later attempt and keep the service alive. */
    private fun discardFailedOverlay() {
        overlayLifecycleOwner?.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        composeView = null
        overlayLifecycleOwner = null
        windowParams = null
        context.stopService(Intent(context, OverlayService::class.java))
    }

    fun handleOrientationChange(orientation: Int) {
        val isLandscape = orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val screenSize = getScreenSize()
        val viewWidth = composeView?.width ?: 0
        val viewHeight = composeView?.height ?: 0

        if (viewWidth > 0 && viewHeight > 0) {
            val (savedX, savedY) = settingsRepository.getOverlayPosition(isLandscape)
            val targetX = savedX.coerceIn(0, (screenSize.x - viewWidth).coerceAtLeast(0))
            val targetY = savedY.coerceIn(0, (screenSize.y - viewHeight).coerceAtLeast(0))

            windowParams?.let { params ->
                params.x = targetX
                params.y = targetY
                if (!_isTemporarilyHidden.value) {
                    composeView?.let { view ->
                        try {
                            windowManager.updateViewLayout(view, params)
                        } catch (e: Exception) {
                            com.framex.app.utils.FrameXLog.e("Failed to update window layout on orientation change", e)
                        }
                    }
                }
            }
        }
    }

    private fun getScreenSize(): android.graphics.Point = windowManager.screenSize()

    companion object {
        private const val EXPANDED_REFRESH_MS = 150L
        private const val COLLAPSED_REFRESH_MS = 500L
    }
}

@Composable
fun OverlayContent(
    mode: String,
    enabledModules: Set<String>,
    enabledModuleIcons: Set<String> = emptySet(),
    cpuHotWarningEnabled: Boolean = true,
    moduleOrder: List<String>,
    opacity: Float,
    textSize: Int = 1,
    overlayScale: Float = 1.0f,
    useMonospace: Boolean,
    colorIndex: Int,
    bgColorIndex: Int = 0,
    borderColorIndex: Int = 0,
    textColorIndex: Int = 0,
    metricsState: com.framex.app.metrics.MetricsState,
    fpsHistory: List<Int> = emptyList(),
    isCollapsed: Boolean = false,
    onToggleCollapse: () -> Unit = {},
    onDrag: (Float, Float) -> Unit,
    onDragEnd: () -> Unit = {},
    onModeToggle: () -> Unit = {},
    tapToCollapse: Boolean = true,
    longPressSwitch: Boolean = true
) {
    val haptics = LocalHapticFeedback.current
    com.framex.app.ui.components.OverlayPreviewContent(
        mode = mode,
        enabledModules = enabledModules,
        enabledModuleIcons = enabledModuleIcons,
        cpuHotWarningEnabled = cpuHotWarningEnabled,
        moduleOrder = moduleOrder,
        opacity = opacity,
        textSize = textSize,
        overlayScale = overlayScale,
        useMonospace = useMonospace,
        colorIndex = colorIndex,
        bgColorIndex = bgColorIndex,
        borderColorIndex = borderColorIndex,
        textColorIndex = textColorIndex,
        metricsState = metricsState,
        fpsHistory = fpsHistory,
        isCollapsed = isCollapsed,
        modifier = Modifier
            .pointerInput(tapToCollapse, longPressSwitch) {
                detectTapGestures(
                    onTap = {
                        if (tapToCollapse) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleCollapse()
                        }
                    },
                    onLongPress = {
                        if (longPressSwitch) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onModeToggle()
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { onDragEnd() },
                    onDragCancel = { onDragEnd() }
                ) { change, dragAmount ->
                    change.consume()
                    onDrag(dragAmount.x, dragAmount.y)
                }
            }
    )
}
