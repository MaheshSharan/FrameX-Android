package com.framex.app.ui.screens.appearance.components

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.framex.app.R
import com.framex.app.ui.screens.about.components.ToggleSettingCard
import com.framex.app.ui.screens.about.components.ToggleSettingRow

/** App-wide look, applied at once. Wallpaper colours exist from Android 12. */
@Composable
fun AppThemeCard(
    wallpaperColors: Boolean,
    pureBlack: Boolean,
    onWallpaperColors: (Boolean) -> Unit,
    onPureBlack: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val supportsWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    ToggleSettingCard(
        sectionTitleRes = R.string.theme_app_section,
        titleRes = R.string.theme_pure_black_title,
        descriptionRes = R.string.theme_pure_black_desc,
        icon = Icons.Default.Palette,
        enabled = pureBlack,
        onToggle = onPureBlack,
        modifier = modifier
    ) {
        if (supportsWallpaper) {
            ToggleSettingRow(
                titleRes = R.string.theme_wallpaper_title,
                descriptionRes = R.string.theme_wallpaper_desc,
                enabled = wallpaperColors,
                onToggle = onWallpaperColors
            )
        }
    }
}
