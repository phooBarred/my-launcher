package com.mylauncher.gestures.handlers

import android.content.Context
import com.mylauncher.LawnchairLauncher
import com.mylauncher.preferences2.PreferenceManager2
import com.mylauncher.qsb.LawnQsbLayout

class OpenSearchGestureHandler(context: Context) : GestureHandler(context) {

    override suspend fun onTrigger(launcher: LawnchairLauncher) {
        val prefs = PreferenceManager2.getInstance(launcher)
        val searchProvider = LawnQsbLayout.getSearchProvider(launcher, prefs)
        searchProvider.launch(launcher)
    }
}
