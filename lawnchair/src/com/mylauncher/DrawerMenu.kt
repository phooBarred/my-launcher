package com.mylauncher

import android.app.AlertDialog
import android.content.Intent
import android.view.View
import android.widget.PopupMenu
import android.widget.Toast
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.mylauncher.preferences.PreferenceManager
import com.mylauncher.ui.preferences.PreferenceActivity

object DrawerMenu {
    fun show(launcher: Launcher, anchor: View) {
        val pages = launcher.appsView.activeRecyclerView?.layoutManager as? DrawerPages
        val popup = PopupMenu(launcher, anchor)
        if (pages != null && PreferenceManager.getInstance(launcher).drawerList.get()) {
            popup.menu.add(R.string.drawer_menu_sort).setOnMenuItemClickListener {
                val choices = arrayOf(
                    launcher.getString(R.string.drawer_menu_alphabetical),
                    launcher.getString(R.string.drawer_menu_custom),
                )
                AlertDialog.Builder(launcher)
                    .setTitle(R.string.drawer_menu_sort)
                    .setSingleChoiceItems(choices, if (pages.isCustom) 1 else 0) { dialog, index ->
                        dialog.dismiss()
                        if (index == 1 && !pages.isCustom) {
                            Toast.makeText(launcher, R.string.drawer_custom_hint, Toast.LENGTH_LONG).show()
                        }
                        pages.setCustom(index == 1)
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
                true
            }
            if (pages.isCustom) {
                popup.menu.add(R.string.drawer_menu_clean).setOnMenuItemClickListener {
                    AlertDialog.Builder(launcher)
                        .setTitle(R.string.drawer_menu_clean)
                        .setMessage(R.string.drawer_menu_clean_detail)
                        .setNegativeButton(android.R.string.cancel, null)
                        .setPositiveButton(R.string.drawer_menu_clean) { _, _ -> pages.clean() }
                        .show()
                    true
                }
            }
        }
        popup.menu.add(R.string.drawer_menu_settings).setOnMenuItemClickListener {
            launcher.startActivity(Intent(launcher, PreferenceActivity::class.java))
            true
        }
        popup.show()
    }
}
