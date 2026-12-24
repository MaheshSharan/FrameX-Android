package com.framex.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framex.app.repository.SettingsRepository
import com.framex.app.ui.featurediscovery.FeatureDiscoveryHost
import com.framex.app.ui.navigation.FrameXNavGraph
import com.framex.app.ui.seasonal.LocalSeasonalActive
import com.framex.app.ui.seasonal.SeasonalConfig
import com.framex.app.ui.theme.FrameXTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val colorIndex by settingsRepository.overlayColorIndex.collectAsStateWithLifecycle()
            val wallpaperColors by settingsRepository.wallpaperColorsEnabled.collectAsStateWithLifecycle()
            val pureBlack by settingsRepository.pureBlackEnabled.collectAsStateWithLifecycle()
            val seasonalEnabled by settingsRepository.seasonalEffectsEnabled.collectAsStateWithLifecycle()
            val seasonalActive = SeasonalConfig.isChristmasSeason() && seasonalEnabled

            CompositionLocalProvider(LocalSeasonalActive provides seasonalActive) {
                FrameXTheme(colorIndex, wallpaperColors, pureBlack) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        FeatureDiscoveryHost {
                            FrameXNavGraph()
                        }
                    }
                }
            }
        }
    }
}
