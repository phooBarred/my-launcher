package com.mylauncher.gestures.handlers

import android.content.Context
import com.mylauncher.LawnchairLauncher
import com.mylauncher.animateToAllApps

open class OpenAppDrawerGestureHandler(context: Context) : GestureHandler(context) {

    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        launcher.animateToAllApps()
    }
}
