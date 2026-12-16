package com.mylauncher.smartspace

import android.os.Bundle
import androidx.activity.ComponentActivity
import com.mylauncher.ui.preferences.PreferenceActivity
import com.mylauncher.ui.preferences.navigation.SmartspaceWidget

class SmartspacePreferencesShortcut : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(PreferenceActivity.createIntent(this, SmartspaceWidget))
        finish()
    }
}
