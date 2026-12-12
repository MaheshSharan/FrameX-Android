package com.framex.app.overlay

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.framex.app.R
import com.framex.app.repository.SettingsRepository
import com.framex.app.ui.theme.FrameXMotion
import com.framex.app.ui.theme.FrameXTheme
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Displays a brief, non-focusable Game-Cube-style top banner when Gaming Mode activates
 * automatically, then animates out after ~1 second.
 */
@Singleton
class GamingActivationBannerOverlay @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeJob: Job? = null
    private var composeView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    fun show() {
        if (!Settings.canDrawOverlays(context)) return
        activeJob?.cancel()
        activeJob = scope.launch {
            dismissImmediate()
            attachBanner()
            delay(TOTAL_LIFETIME_MS)
            dismissImmediate()
        }
    }

    private fun attachBanner() {
        val owner = OverlayLifecycleOwner().apply { start() }
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                FrameXTheme(colorIndex = settingsRepository.overlayColorIndex.value) {
                    GamingActivatedBanner(onFinished = { dismissImmediate() })
                }
            }
        }
        val topOffsetPx = (TOP_OFFSET_DP * context.resources.displayMetrics.density).toInt()
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = topOffsetPx
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        try {
            windowManager.addView(view, params)
            composeView = view
            lifecycleOwner = owner
        } catch (e: RuntimeException) {
            FrameXLog.w("Failed to attach activation banner overlay", e)
            owner.destroy()
        }
    }

    private fun dismissImmediate() {
        val view = composeView
        val owner = lifecycleOwner
        composeView = null
        lifecycleOwner = null
        if (view != null) {
            runCatching { windowManager.removeViewImmediate(view) }
        }
        owner?.destroy()
    }

    private companion object {
        const val TOP_OFFSET_DP = 36
        const val HOLD_MS = 1_000L
        const val ENTER_MS = 260
        const val EXIT_MS = 240
        const val TOTAL_LIFETIME_MS = 2_500L
    }
}

@Composable
private fun GamingActivatedBanner(onFinished: () -> Unit) {
    val reduceMotion = FrameXMotion.rememberReduceMotion()
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
        delay(1_000L + if (reduceMotion) 0L else 260L)
        visible = false
        delay(if (reduceMotion) 0L else 260L)
        onFinished()
    }

    val enterSpec = tween<Float>(if (reduceMotion) 0 else 240)
    val slideEnter = tween<androidx.compose.ui.unit.IntOffset>(if (reduceMotion) 0 else 260)
    val slideExit = tween<androidx.compose.ui.unit.IntOffset>(if (reduceMotion) 0 else 240)

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(slideEnter) { -it } + fadeIn(enterSpec) +
            scaleIn(initialScale = 0.92f, animationSpec = enterSpec),
        exit = slideOutVertically(slideExit) { -it } + fadeOut(tween(if (reduceMotion) 0 else 200))
    ) {
        BannerPill(reduceMotion = reduceMotion)
    }
}

@Composable
private fun BannerPill(reduceMotion: Boolean) {
    val accent = MaterialTheme.colorScheme.primary
    val sweepProgress = if (reduceMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "bannerSweep")
        transition.animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(tween(durationMillis = 1_100, easing = LinearEasing)),
            label = "sweep"
        ).value
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            accent.copy(alpha = 0.25f),
            accent.copy(alpha = 0.95f),
            Color.White.copy(alpha = 0.7f),
            accent.copy(alpha = 0.25f)
        ),
        start = Offset(sweepProgress * 400f - 140f, 0f),
        end = Offset(sweepProgress * 400f + 140f, 80f)
    )

    Box(
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(CircleShape)
            .background(Color(0xE80A0C12))
            .border(1.2.dp, borderBrush, CircleShape)
            .padding(horizontal = 18.dp, vertical = 11.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .background(accent.copy(alpha = 0.2f), CircleShape)
                    .border(1.dp, accent.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Bolt,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = stringResource(R.string.auto_gaming_activated_banner),
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.3.sp
            )
        }
    }
}
