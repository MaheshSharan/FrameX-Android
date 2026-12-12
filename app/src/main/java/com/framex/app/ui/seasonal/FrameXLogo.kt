package com.framex.app.ui.seasonal

import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import com.framex.app.R

/**
 * Centralized FrameX logo that swaps to the transparent Santa-hat PNG during the holiday window.
 * [vectorScale] compensates for internal padding in `framex_logo.xml`; the holiday PNG fills its
 * bounds naturally and only needs a slight scale so the hat is never clipped.
 */
@Composable
fun FrameXLogo(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    vectorScale: Float = 1f
) {
    val isSeasonal = LocalSeasonalActive.current
    val logoRes = if (isSeasonal) R.drawable.framex_logo_christmas else R.drawable.framex_logo
    val scale = if (isSeasonal) 1.05f else vectorScale
    Image(
        painter = painterResource(id = logoRes),
        contentDescription = contentDescription,
        modifier = modifier.graphicsLayer(scaleX = scale, scaleY = scale)
    )
}
