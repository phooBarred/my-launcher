package com.mylauncher.allapps

import android.content.Context
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.mylauncher.data.folder.model.FolderOrderUtils
import com.mylauncher.data.folder.model.FolderViewModel
import com.mylauncher.launcher
import com.mylauncher.preferences.PreferenceManager
import com.mylauncher.preferences2.PreferenceManager2
import com.mylauncher.util.categorizeAppsWithSystemAndGoogle
import com.android.launcher3.InvariantDeviceProfile.OnIDPChangeListener
import com.android.launcher3.allapps.AllAppsStore
import com.android.launcher3.allapps.AlphabeticalAppsList
import com.android.launcher3.allapps.AppInfoComparator
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem
import com.android.launcher3.allapps.PrivateProfileManager
import com.android.launcher3.allapps.WorkProfileManager
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.util.LabelComparator
import com.android.launcher3.views.ActivityContext
import com.patrykmichalik.opto.core.onEach
import com.patrykmichalik.opto.core.firstBlocking
import java.util.function.Predicate

@Suppress("SYNTHETIC_PROPERTY_WITHOUT_JAVA_ORIGIN")
class LawnchairAlphabeticalAppsList<T>(
    private val context: T,
    private val appsStore: AllAppsStore<T>,
    workProfileManager: WorkProfileManager?,
    privateProfileManager: PrivateProfileManager?,
) : AlphabeticalAppsList<T>(context, appsStore, workProfileManager, privateProfileManager),
    OnIDPChangeListener
    where T : Context, T : ActivityContext {

    private var hiddenApps: Set<String> = setOf()
    private val prefs2 = PreferenceManager2.getInstance(context)
    private val prefs = PreferenceManager.getInstance(context)

    private val viewModel: FolderViewModel by (context as ComponentActivity).viewModels()
    private var folderList: List<FolderInfo> = emptyList()
    private val filteredList = mutableListOf<AppInfo>()
    private val appOrder = AppInfoComparator(context)

    init {
        context.launcher.deviceProfile.inv.addOnChangeListener(this)
        try {
            prefs2.hiddenApps.onEach(launchIn = context.launcher.lifecycleScope) {
                hiddenApps = it
                onAppsUpdated()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to initialize hidden apps", t)
        }
        observeFolders()
    }

    private fun observeFolders() {
        viewModel.foldersLiveData.observe(context as LifecycleOwner) { folders ->
            folderList = folders
            updateAdapterItems()
        }
    }

    override fun updateItemFilter(itemFilter: Predicate<ItemInfo>?) {
        mItemFilter = Predicate { info ->
            require(info is AppInfo) { "`info` must be an instance of `AppInfo`." }
            val componentKey = info.toComponentKey().toString()
            (itemFilter?.test(info) != false) && !hiddenApps.contains(componentKey)
        }
        onAppsUpdated()
    }

    override fun addAppsWithSections(appList: List<AppInfo?>?, startPosition: Int): Int {
        if (appList.isNullOrEmpty()) return startPosition
        val drawerListDefault = prefs.drawerList.get()
        filteredList.clear()
        var position = startPosition

        // Show app drawer folders only on main profile, to prevent state complexity
        if (isWorkOrPrivateSpace(appList)) return super.addAppsWithSections(appList, position)

        if (!drawerListDefault) {
            val validApps = appList.mapNotNull { it }
            val finalCategorizedApps = categorizeAppsWithSystemAndGoogle(validApps, context)

            val labels = LabelComparator()
            finalCategorizedApps.entries.sortedWith { left, right ->
                when {
                    left.value.size == 1 && right.value.size == 1 -> appOrder.compare(left.value.first(), right.value.first())
                    left.value.size == 1 -> 1
                    right.value.size == 1 -> -1
                    else -> labels.compare(left.key, right.key)
                }
            }.forEach { (category, apps) ->
                if (apps.size == 1) {
                    mAdapterItems.add(AdapterItem.asApp(apps.first()))
                } else {
                    val folderInfo = FolderInfo().apply {
                        title = category
                        apps.sortedWith(appOrder).forEachIndexed { index, app ->
                            add(AppInfo(app).apply { rank = index })
                        }
                    }
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                }
                position++
            }
        } else {
            val visible = appList.filterNotNull().associateBy { it.componentKey }
            FolderOrderUtils.ordered(
                folderList,
                prefs.sortDrawerFolders.get() || prefs2.drawerPages.firstBlocking(),
                prefs.drawerListOrder.get(),
            ).forEach { folder ->
                // Display the live labels in drawer order without rewriting stored ranks or Home copies.
                val members = folder.getContents()
                    .mapNotNull { visible[it.componentKey] }
                    .distinctBy { it.componentKey }
                    .sortedWith(appOrder)
                if (members.isNotEmpty()) {
                    val folderInfo = FolderInfo().apply {
                        drawerId = folder.id
                        title = folder.title
                        members.forEachIndexed { index, app ->
                            add(AppInfo(app).apply { rank = index })
                        }
                    }
                    if (prefs.folderApps.get()) filteredList.addAll(members)
                    mAdapterItems.add(AdapterItem.asFolder(folderInfo))
                    position++
                }
            }
            val remainingApps = appList.filterNot { app -> filteredList.contains(app) && prefs.folderApps.get() }
            position = super.addAppsWithSections(remainingApps, position)
        }

        return position
    }

    override fun onIdpChanged(modelPropertiesChanged: Boolean) {
        onAppsUpdated()
    }
}
