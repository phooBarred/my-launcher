package com.mylauncher

import android.app.AlertDialog
import android.content.SharedPreferences
import android.os.Process
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.android.launcher3.Launcher
import com.android.launcher3.R
import com.android.launcher3.folder.Folder
import com.android.launcher3.util.ComponentKey
import com.mylauncher.data.AppDatabase
import com.mylauncher.preferences2.PreferenceManager2
import com.patrykmichalik.opto.core.firstBlocking
import kotlinx.coroutines.launch

object FolderActions {
    @JvmStatic
    fun chooseTint(folder: Folder, prefs: SharedPreferences, key: String, refresh: Runnable) {
        val colors = intArrayOf(0, 0xFF548DEA.toInt(), 0xFF25BB9F.toInt(), 0xFFA57ADA.toInt(),
            0xFFE27778.toInt(), 0xFFF6B84A.toInt())
        val names = arrayOf("Default", "Blue", "Mint", "Violet", "Rose", "Amber")
        AlertDialog.Builder(folder.context)
            .setTitle(R.string.folder_choose_tint)
            .setSingleChoiceItems(names, colors.indexOf(prefs.getInt(key, 0))) { dialog, index ->
                val edit = prefs.edit()
                if (index == 0) edit.remove(key) else edit.putInt(key, colors[index])
                edit.apply()
                refresh.run()
                dialog.dismiss()
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }

    @JvmStatic
    fun rename(folder: Folder, value: String) {
        val info = folder.info
        val launcher = Launcher.getLauncher(folder.context)
        val oldTitle = info.title
        info.setTitle(value, null)
        launcher.lifecycleScope.launch {
            try {
                val dao = AppDatabase.INSTANCE.get(launcher).folderDao()
                check(dao.rename(info.drawerId, value, System.currentTimeMillis()) == 1)
            } catch (e: Exception) {
                info.setTitle(oldTitle, null)
                Toast.makeText(launcher, "Could not rename folder", Toast.LENGTH_SHORT).show()
            }
        }
    }

    @JvmStatic
    fun addApps(folder: Folder) {
        val launcher = Launcher.getLauncher(folder.context)
        val info = folder.info
        val drawer = folder.isInAppDrawer
        val prefs = PreferenceManager2.getInstance(launcher)
        if (!drawer && prefs.lockHomeScreen.firstBlocking()) return
        launcher.lifecycleScope.launch {
            val dao = AppDatabase.INSTANCE.get(launcher).folderDao()
            val excluded = prefs.hiddenApps.firstBlocking().toMutableSet()
            info.getContents().forEach { item ->
                item.targetComponent?.let { excluded.add(ComponentKey(it, item.user).toString()) }
            }
            // A bulk add must never quietly remove an app from another drawer folder.
            if (drawer) excluded.addAll(dao.filedComponents())
            if (!folder.isAttachedToWindow || folder.info !== info) return@launch
            val choices = launcher.appsView.appsStore.apps
                .filter { it.user == Process.myUserHandle() && it.toComponentKey().toString() !in excluded }
                .distinctBy { it.toComponentKey() }
                .sortedBy { it.title.toString().lowercase() }
            if (choices.isEmpty()) {
                Toast.makeText(launcher, "No more available apps", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val selected = BooleanArray(choices.size)
            val labels = choices.map { it.title.toString() }.toTypedArray()
            AlertDialog.Builder(launcher)
                .setTitle(R.string.folder_add_apps)
                .setMultiChoiceItems(labels, selected) { _, index, checked -> selected[index] = checked }
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton("Add") { _, _ ->
                    val apps = choices.filterIndexed { i, _ -> selected[i] }
                    if (apps.isEmpty() || !folder.isAttachedToWindow || folder.info !== info) return@setPositiveButton
                    if (drawer) {
                        launcher.lifecycleScope.launch {
                            try {
                                val keys = apps.map { it.toComponentKey().toString() }
                                dao.appendUnfiled(info.drawerId, keys)
                                folder.close(false)
                            } catch (e: Exception) {
                                Toast.makeText(launcher, "Could not add apps", Toast.LENGTH_SHORT).show()
                            }
                        }
                    } else if (!prefs.lockHomeScreen.firstBlocking()) {
                        apps.forEach { info.add(it.makeWorkspaceItem(launcher)) }
                        folder.requestLayout()
                    }
                }
                .show()
        }
    }
}
