package com.framex.app.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.framex.app.metrics.METRIC_MODULE_REGISTRY
import com.framex.app.metrics.metricValueFor
import com.framex.app.metrics.resolveMetricModuleOrder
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

        FrameXLog.d("Creating new ComposeView...")
        composeView = ComposeView(context).apply {
            setContent {
                FrameXTheme {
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
                    val isCollapsed by _isOverlayCollapsed.collectAsStateWithLifecycle()
                    val fpsHistory by metricsEngine.fpsHistory.collectAsStateWithLifecycle()
                    val metricsState by produceState(
                        initialValue = metricsEngine.metricsState.value,
                        isCollapsed
                    ) {
                        while (true) {
                            value = metricsEngine.metricsState.value
                            delay(if (isCollapsed) 500L else 150L)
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
                        onDrag = { dx, dy ->
                            windowParams?.let { p ->
                                dragAccumulatorX += dx
                                dragAccumulatorY += dy

                                val moveX = dragAccumulatorX.toInt()
                                val moveY = dragAccumulatorY.toInt()

                                if (moveX != 0 || moveY != 0) {
                                    p.x += moveX
                                    p.y += moveY
                                    dragAccumulatorX -= moveX
                                    dragAccumulatorY -= moveY

                                    val screenSize = getScreenSize()
                                    val viewWidth = composeView?.width ?: 0
                                    val viewHeight = composeView?.height ?: 0
                                    p.x = p.x.coerceIn(0, (screenSize.x - viewWidth).coerceAtLeast(0))
                                    p.y = p.y.coerceIn(0, (screenSize.y - viewHeight).coerceAtLeast(0))

                                    composeView?.let { windowManager.updateViewLayout(it, p) }
                                }
                            }
                        },
                        onDragEnd = {
                            dragAccumulatorX = 0f
                            dragAccumulatorY = 0f
                            windowParams?.let { p ->
                                val currentOrientation = context.resources.configuration.orientation
                                val isCurrentLandscape = currentOrientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                settingsRepository.setOverlayPosition(isCurrentLandscape, p.x, p.y)
                                auditLogRepository.addLog("Overlay: Position Updated", "x=${p.x}, y=${p.y} (landscape=$isCurrentLandscape)", LogStatus.INFO)
                            }
                        },
                        onModeToggle = {
                            // Long-press the overlay to cycle Compact → Minimal → Expanded → Compact
                            // without leaving the game.
                            val modes = listOf("Compact", "Minimal", "Expanded")
                            val current = settingsRepository.overlayMode.value
                            val next = modes[(modes.indexOf(current) + 1) % modes.size]
                            settingsRepository.setOverlayMode(next)
                            auditLogRepository.addLog("Overlay: Mode Cycled", "$current -> $next", LogStatus.INFO)
                        }
                    )
                }
            }
        }

        val lifecycleOwner = OverlayLifecycleOwner()
        overlayLifecycleOwner = lifecycleOwner
        lifecycleOwner.performRestore(null)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        composeView?.setViewTreeLifecycleOwner(lifecycleOwner)
        composeView?.setViewTreeSavedStateRegistryOwner(lifecycleOwner)
        composeView?.setViewTreeViewModelStoreOwner(lifecycleOwner)
        // Explicitly transparent so the window's RGBA_8888 pixel format can show through.
        // Without this, the View default background can block alpha compositing on some ROMs.
        composeView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        
        composeView?.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            val width = right - left
            val height = bottom - top
            val oldWidth = oldRight - oldLeft
            val oldHeight = oldBottom - oldTop
            
            if (width > 0 && height > 0 && (width != oldWidth || height != oldHeight)) {
                val screenSize = getScreenSize()
                windowParams?.let { params ->
                    val clampedX = params.x.coerceIn(0, (screenSize.x - width).coerceAtLeast(0))
                    val clampedY = params.y.coerceIn(0, (screenSize.y - height).coerceAtLeast(0))
                    if (clampedX != params.x || clampedY != params.y) {
                        params.x = clampedX
                        params.y = clampedY
                        composeView?.let { view ->
                            try {
                                windowManager.updateViewLayout(view, params)
                            } catch (e: Exception) {
                                FrameXLog.e("Failed to update window layout bounds", e)
                            }
                        }
                    }
                }
            }
        }
        
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleOwner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        val isLandscape = context.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val (savedX, savedY) = settingsRepository.getOverlayPosition(isLandscape)

        windowParams = WindowManager.LayoutParams(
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
            gravity = Gravity.TOP or Gravity.START
            x = if (savedX == -1) DEFAULT_OVERLAY_POSITION_X else savedX
            y = if (savedY == -1) DEFAULT_OVERLAY_POSITION_Y else savedY
        }

        try {
            windowManager.addView(composeView, windowParams)
            _isOverlayVisible.value = true
            metricsEngine.setOverlayActive(true)
            auditLogRepository.addLog("Overlay: Visible", "Mode: ${settingsRepository.overlayMode.value}, modules=${settingsRepository.enabledModules.value.size}", LogStatus.SUCCESS)
            FrameXLog.d("Overlay successfully added to WindowManager.")
        } catch (e: Exception) {
            auditLogRepository.addLog("Overlay: Error", e.message ?: "Failed to add overlay", LogStatus.FAILED)
            FrameXLog.e("Failed to add overlay to WindowManager: ${e.message}", e)
        }
    }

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
        metricsEngine.setOverlayActive(false)
        auditLogRepository.addLog("Overlay: Hidden", "Overlay removed from WindowManager", LogStatus.INFO)
        metricsEngine.resetSessionTimer()
    }

    fun handleOrientationChange(orientation: Int) {
        val isLandscape = orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val screenSize = getScreenSize()
        val viewWidth = composeView?.width ?: 0
        val viewHeight = composeView?.height ?: 0

        if (viewWidth > 0 && viewHeight > 0) {
            val (savedX, savedY) = settingsRepository.getOverlayPosition(isLandscape)
            var targetX = savedX
            var targetY = savedY

            if (targetX == -1 || targetY == -1) {
                targetX = (screenSize.x - viewWidth) / 2
                targetY = (screenSize.y - viewHeight) / 2
            } else {
                targetX = targetX.coerceIn(0, (screenSize.x - viewWidth).coerceAtLeast(0))
                targetY = targetY.coerceIn(0, (screenSize.y - viewHeight).coerceAtLeast(0))
            }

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
        private const val DEFAULT_OVERLAY_POSITION_X = 100
        private const val DEFAULT_OVERLAY_POSITION_Y = 100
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
    onModeToggle: () -> Unit = {}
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
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleCollapse()
                    },
                    onLongPress = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onModeToggle()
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
