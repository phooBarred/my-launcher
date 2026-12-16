package com.mylauncher.ui.util

import com.android.launcher3.BuildConfig

fun isPlayStoreFlavor(): Boolean = BuildConfig.FLAVOR_channel == "play"
