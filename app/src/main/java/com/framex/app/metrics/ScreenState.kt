package com.framex.app.metrics

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether the display is on, for anything that must stop sampling when nobody can see it.
 * The receiver lives as long as the process, like the singleton that owns it.
 */
@Singleton
class ScreenState @Inject constructor(@ApplicationContext context: Context) {

    private val _isOn = MutableStateFlow(
        context.getSystemService(PowerManager::class.java)?.isInteractive ?: true
    )
    val isOn: StateFlow<Boolean> = _isOn.asStateFlow()

    init {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                _isOn.value = intent?.action != Intent.ACTION_SCREEN_OFF
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }
}
