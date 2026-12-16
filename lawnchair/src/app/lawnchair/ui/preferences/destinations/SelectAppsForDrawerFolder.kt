package com.mylauncher.ui.preferences.destinations

import android.content.Context
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mylauncher.data.folder.model.FolderViewModel
import com.mylauncher.ui.preferences.LocalIsExpandedScreen
import com.mylauncher.ui.preferences.components.AppItem
import com.mylauncher.ui.preferences.components.AppItemPlaceholder
import com.mylauncher.ui.preferences.components.layout.PreferenceLazyColumn
import com.mylauncher.ui.preferences.components.layout.PreferenceScaffold
import com.mylauncher.ui.preferences.components.layout.preferenceGroupItems
import com.mylauncher.ui.preferences.components.reorderable.PositionalListItem
import com.mylauncher.ui.preferences.components.reorderable.PositionalMapper
import com.mylauncher.ui.preferences.components.reorderable.PositionalOrderMenu
import com.mylauncher.ui.preferences.components.reorderable.PositionalReorderer
import com.mylauncher.util.App
import com.mylauncher.util.appsState
import com.android.launcher3.R
import com.android.launcher3.util.ComponentKey

@Composable
fun SelectAppsForDrawerFolder(
    folderInfoId: Int?,
    modifier: Modifier = Modifier,
    viewModel: FolderViewModel = viewModel(),
) {
    if (folderInfoId == null) {
        val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        backDispatcher?.onBackPressed()
        return
    }

    val context = LocalContext.current
    val apps by appsState()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val folderInfo by viewModel.folderInfo.collectAsStateWithLifecycle()

    var allFolderPackages by remember { mutableStateOf(emptySet<String>()) }
    var filterNonUniqueItems by remember { mutableStateOf(true) }

    val activeIds = remember(folderInfo) {
        folderInfo?.getContents()?.map { ComponentKey(it.targetComponent, it.user).toString() } ?: emptyList()
    }

    val (positionalItems, activeCount) = remember(apps, activeIds, filterNonUniqueItems, allFolderPackages) {
        val filtered = apps.filter { app ->
            if (filterNonUniqueItems) {
                !allFolderPackages.contains(app.key.componentName.packageName) ||
                    activeIds.contains(app.key.toString())
            } else {
                true
            }
        }
        PositionalMapper.prepareCategorizedItems(
            allItems = filtered,
            enabledIds = activeIds,
            idSelector = { it.key.toString() },
        )
    }

    LaunchedEffect(folders) {
        allFolderPackages = folders.flatMap { it.getContents() }
            .mapNotNull { it.targetPackage }
            .toSet()
    }

    LaunchedEffect(folderInfoId) {
        viewModel.setFolderInfo(folderInfoId, false)
    }

    val loading = folderInfo == null && apps.isEmpty()

    PreferenceScaffold(
        label = if (loading) {
            stringResource(R.string.loading)
        } else {
            stringResource(R.string.x_with_y_count, folderInfo?.title.toString(), activeCount)
        },
        modifier = modifier,
        actions = {
            if (!loading) {
                PositionalOrderMenu(
                    items = positionalItems,
                    activeCount = activeCount,
                    onUpdate = { newList, newCount ->
                        val sorted = PositionalMapper.sortInactiveItems(newList, newCount) { it.label }
                        updateViewModel(sorted, newCount, apps, context, viewModel, folderInfoId, folderInfo?.title.toString())
                    },
                    additionalContent = { hideMenu ->
                        DropdownMenuItem(
                            onClick = {
                                filterNonUniqueItems = !filterNonUniqueItems
                                hideMenu()
                            },
                            trailingIcon = {
                                if (filterNonUniqueItems) Icon(Icons.Rounded.Check, null)
                            },
                            text = { Text(stringResource(R.string.folders_filter_duplicates)) },
                        )
                    },
                )
            }
        },
        isExpandedScreen = LocalIsExpandedScreen.current,
    ) {
        Crossfade(targetState = loading, label = "") { isLoading ->
            if (isLoading) {
                PreferenceLazyColumn(it, enabled = false, state = rememberLazyListState()) {
                    preferenceGroupItems(
                        count = 20,
                        isFirstChild = true,
                        dividerStartIndent = 40.dp,
                    ) {
                        AppItemPlaceholder {
                            Spacer(Modifier.width(24.dp))
                        }
                    }
                }
            } else {
                PositionalAppListPreference(
                    items = positionalItems,
                    activeCount = activeCount,
                    onOrderChange = { newList, newCount ->
                        val sorted = PositionalMapper.sortInactiveItems(newList, newCount) { it.label }
                        updateViewModel(sorted, newCount, apps, context, viewModel, folderInfoId, folderInfo?.title.toString())
                    },
                    contentPadding = it,
                )
            }
        }
    }
}

@Composable
private fun PositionalAppListPreference(
    items: List<PositionalListItem<App>>,
    activeCount: Int,
    onOrderChange: (newList: List<PositionalListItem<App>>, newEnabledCount: Int) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    PositionalReorderer(
        items = items,
        activeCount = activeCount,
        onOrderChange = onOrderChange,
        itemContent = { app, dragHandle, toggle ->
            AppItem(
                app = app,
                onClick = {},
                widget = dragHandle,
                endWidget = toggle,
            )
        },
        labelSelector = { it.label },
        contentPadding = contentPadding,
        modifier = modifier,
    )
}

private fun updateViewModel(
    newList: List<PositionalListItem<App>>,
    newCount: Int,
    apps: List<App>,
    context: Context,
    viewModel: FolderViewModel,
    folderId: Int,
    title: String,
) {
    val activePackageNames = PositionalMapper.getEnabledKeys(newList, newCount).toSet()

    val newSelection = activePackageNames.mapNotNull { keyString ->
        val app = apps.find { it.key.toString() == keyString }
        app?.toAppInfo(context)?.apply {
            rank = activePackageNames.indexOf(keyString)
        }
    }

    viewModel.updateFolderItems(folderId, title, newSelection)
}
