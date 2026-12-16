package com.mylauncher.ui.preferences.components.colorpreference

import android.content.Context
import androidx.compose.runtime.Composable
import com.mylauncher.ui.theme.lightenColor

class ColorPreferenceEntry<T>(
    val value: T,
    val label: @Composable () -> String,
    val lightColor: (Context) -> Int,
    val darkColor: (Context) -> Int = { context -> lightenColor(lightColor(context)) },
)
