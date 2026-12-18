package com.mylauncher

import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Process
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.BubbleTextView
import com.android.launcher3.R
import com.android.launcher3.DropTarget.DragObject
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites
import com.android.launcher3.dragndrop.DragOptions
import com.android.launcher3.folder.Folder
import com.android.launcher3.folder.FolderGridOrganizer
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.graphics.DragPreviewProvider
import com.android.launcher3.model.data.AppInfo
import com.android.launcher3.model.data.FolderInfo
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.touch.ItemLongClickListener
import com.mylauncher.data.AppDatabase
import com.mylauncher.preferences.PreferenceManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Stay in All Apps until the pointer reaches Home. Only ACTION_UP commits a drawer change. */
class DrawerDrag(
    private val launcher: Launcher,
    item: ItemInfo,
    private val source: Folder?,
    private val popup: DragOptions.PreDragCondition?,
    private val locked: Boolean,
) : DragOptions.PreDragCondition {
    private val movingFolder = item is FolderInfo
    private val key = when (item) {
        is AppInfo -> item.toComponentKey().toString()
        is FolderInfo -> "folder:" + item.drawerId
        else -> error("Unsupported drawer item")
    }
    private val sourceId = source?.info?.drawerId?.takeIf { it > 0 }
    private val layer = launcher.dragLayer
    private val list = launcher.appsView.activeRecyclerView
    private val custom = (list.layoutManager as? DrawerPages)?.takeIf { it.isCustom && source == null }
    private val density = launcher.resources.displayMetrics.density
    private val bar = TextView(launcher).apply {
        gravity = Gravity.CENTER
        setTextColor(Color.WHITE)
        textSize = 15f
        setSingleLine()
        ellipsize = TextUtils.TruncateAt.END
        setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
        background = GradientDrawable().apply {
            setColor(Color.rgb(20, 45, 72))
            cornerRadius = 24 * density
        }
    }
    private var active = false
    private var home = false
    private val manualFolders = PreferenceManager.getInstance(launcher).drawerList.get()
    private val halo = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setStroke((2.5f * density).toInt(), Color.rgb(67, 201, 173))
    }
    private val area = Rect()
    private val origin = IntArray(2)
    private val screen = IntArray(2)
    private var over: View? = null
    private var side = 0
    private var moved = false
    private val advance = object : Runnable {
        override fun run() {
            if (!active || side == 0) return
            val pages = list.layoutManager as? DrawerPages
            highlight(null)
            custom?.clearTarget()
            if (pages == null) list.smoothScrollBy(0, list.height / 2 * side) else pages.turn(side, custom != null)
            layer.postDelayed(this, 800)
        }
    }

    override fun onPreDragStart(dragObject: DragObject) {
        popup?.onPreDragStart(dragObject)
    }

    override fun shouldStartDrag(distanceDragged: Double) = home

    private fun target(x: Int, y: Int): View? {
        if (movingFolder || !manualFolders || list.scrollState != RecyclerView.SCROLL_STATE_IDLE) return null
        layer.getLocationOnScreen(origin)
        val sx = x + origin[0]
        val sy = y + origin[1]
        for (index in 0 until list.childCount) {
            val cell = list.getChildAt(index)
            if (!cell.isShown || !cell.getGlobalVisibleRect(area) || !area.contains(sx, sy)) continue
            if (cell is BubbleTextView) {
                val app = cell.tag as? AppInfo ?: continue
                if (app.user != Process.myUserHandle() || app.toComponentKey().toString() == key) continue
                // The rows can be quite tall. Limit the drop zone to the icon and a small touch margin.
                cell.getLocationOnScreen(screen)
                cell.getIconBounds(area)
                val margin = ((if (custom != null) 2 else 10) * density).toInt()
                area.inset(-margin, -margin)
                if (area.contains(sx - screen[0], sy - screen[1])) return cell
            } else if (cell is ViewGroup) {
                val folder = cell.getChildAt(0) as? FolderIcon ?: continue
                val id = (folder.tag as? FolderInfo)?.drawerId ?: continue
                if (id > 0 && id != sourceId && folder.getGlobalVisibleRect(area) && area.contains(sx, sy)) {
                    if (custom != null) {
                        folder.getLocationOnScreen(screen)
                        val size = launcher.deviceProfile.allAppsIconSizePx
                        if (kotlin.math.abs(sx - screen[0] - folder.width / 2) > size / 2 ||
                            sy - screen[1] - folder.paddingTop !in 0..size
                        ) continue
                    }
                    return folder
                }
            }
        }
        return null
    }

    private fun highlight(icon: View?) {
        if (over === icon) return
        over?.overlay?.remove(halo)
        (over as? FolderIcon)?.apply { scaleX = 1f; scaleY = 1f }
        over = icon
        if (icon is BubbleTextView) {
            icon.getIconBounds(area)
            val padding = (5 * density).toInt()
            area.inset(-padding, -padding)
            halo.bounds = area
            icon.overlay.add(halo)
        } else if (icon is FolderIcon) {
            icon.scaleX = 1.14f
            icon.scaleY = 1.14f
        }
    }

    // The adapter and its visible children can be replaced on separate frames after a Room write.
    // Wait for the actual bound icon, even if the recycler bounds never change.
    private suspend fun showNewFolder(id: Int) {
        var scrolled = false
        repeat(30) {
            delay(if (it == 0) 200L else 65L)
            val drawer = launcher.appsView
            val current = drawer.activeRecyclerView ?: return
            if (!current.isShown || !current.hasWindowFocus() || drawer.isSearching ||
                launcher.dragController.isDragging || Folder.getOpen(launcher) != null ||
                current.scrollState != RecyclerView.SCROLL_STATE_IDLE
            ) return
            if (current.isComputingLayout || current.hasPendingAdapterUpdates()) return@repeat

            for (i in 0 until current.childCount) {
                val cell = current.getChildAt(i) as? ViewGroup ?: continue
                val icon = cell.getChildAt(0) as? FolderIcon ?: continue
                if ((icon.tag as? FolderInfo)?.drawerId == id && icon.isShown) {
                    icon.performClick()
                    return
                }
            }
            if (!scrolled) {
                val position = current.apps.adapterItems.indexOfFirst { it.folderInfo?.drawerId == id }
                if (position >= 0) {
                    scrolled = true
                    current.scrollToPosition(position)
                }
            }
        }
    }

    private fun slot(x: Int, y: Int, show: Boolean): Int {
        val pages = custom ?: return -1
        if (list.scrollState != RecyclerView.SCROLL_STATE_IDLE) return -1
        layer.getLocationOnScreen(origin)
        list.getLocationOnScreen(screen)
        return pages.target(x + origin[0] - screen[0], y + origin[1] - screen[1], show)
    }

    fun move(x: Int, y: Int, distance: Int) {
        if (!active) {
            if (distance < 14 * density) return
            active = true
            source?.close(false)
            AbstractFloatingView.closeOpenViews(launcher, false, AbstractFloatingView.TYPE_ACTION_POPUP)
            layer.addView(bar, (layer.width * .86f).toInt(), (50 * density).toInt())
            bar.x = layer.width * .07f
            bar.y = (launcher.deviceProfile.insets.top + 6 * density)
            bar.elevation = 8 * density
        }
        moved = true
        val top = y < bar.y + 52 * density
        val remove = top && sourceId != null && (x > layer.width / 2 || locked)
        home = top && !remove && !locked
        highlight(if (top) null else target(x, y))
        custom?.clearTarget()
        if (!top && over == null) slot(x, y, true)
        bar.text = when {
            remove -> "Release to take out of folder"
            over?.tag is AppInfo -> launcher.getString(R.string.drawer_create_with, (over?.tag as AppInfo).title)
            over?.tag is FolderInfo -> "Move to " + (over?.tag as FolderInfo).title
            custom != null -> (if (locked) "" else "↑  Home   •   ") + launcher.getString(R.string.drawer_custom_move)
            locked && sourceId != null -> "Take out of folder"
            locked -> launcher.getString(R.string.drawer_drop_hint)
            sourceId != null -> "↑  Home                 Take out of folder"
            !manualFolders -> "↑  Home"
            else -> "↑  Home   •   " + launcher.getString(R.string.drawer_drop_hint)
        }
        val next = when {
            top -> 0
            list.layoutManager is DrawerPages -> when {
                x < 22 * density -> -1
                x > layer.width - 22 * density -> 1
                else -> 0
            }
            y < bar.y + 85 * density -> -1
            y > layer.height - 70 * density -> 1
            else -> 0
        }
        if (side != next) {
            layer.removeCallbacks(advance)
            side = next
            if (side != 0) layer.postDelayed(advance, 550)
        }
    }

    fun release(x: Int, y: Int) {
        if (!active || home || list.scrollState != RecyclerView.SCROLL_STATE_IDLE) return
        if (x !in 0 until layer.width || y !in 0 until layer.height) return
        val remove = sourceId != null && y < bar.y + 52 * density && (x > layer.width / 2 || locked)
        val drop = if (remove) null else target(x, y)?.tag
        if (!remove && drop == null) {
            if (y >= bar.y + 52 * density) custom?.move(key, slot(x, y, false))
            return
        }
        val to = (drop as? FolderInfo)?.drawerId
        val other = (drop as? AppInfo)?.toComponentKey()?.toString()
        if (!remove && to == null && other == null) return
        val dao = AppDatabase.INSTANCE.get(launcher).folderDao()
        launcher.lifecycleScope.launch {
            val message = try {
                if (other != null) {
                    val placeFolder = custom?.prepareGroup(key, other)
                    val id = dao.groupApps(key, sourceId, other, launcher.getString(R.string.drawer_new_folder))
                    if (id != null) {
                        placeFolder?.accept(id)
                        showNewFolder(id)
                        return@launch
                    }
                    launcher.getString(R.string.drawer_pair_filed)
                } else if (!dao.move(key, sourceId, to)) "No change"
                else if (remove) "Taken out of folder" else "Moved to folder"
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (other == null) "Could not save the move" else launcher.getString(R.string.drawer_pair_error)
            }
            Toast.makeText(launcher, message, Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPreDragEnd(dragObject: DragObject, dragStarted: Boolean) {
        layer.removeCallbacks(advance)
        custom?.endMove()
        highlight(null)
        if (active) {
            layer.removeView(bar)
            active = false
        }
        popup?.onPreDragEnd(dragObject, dragStarted || moved)
    }

    companion object {
        @JvmStatic
        fun copyToHome(icon: FolderIcon, original: FolderInfo): Boolean {
            val launcher = Launcher.getLauncher(icon.context)
            if (!ItemLongClickListener.canStartDrag(launcher)) return false
            val copy = FolderInfo().apply {
                title = original.title
                container = Favorites.CONTAINER_DESKTOP
                drawerCopy = true
                options = FolderInfo.FLAG_MANUAL_FOLDER_NAME or FolderInfo.FLAG_DRAWER_SNAPSHOT
            }
            original.getContents().filterIsInstance<AppInfo>().forEach { copy.add(it.makeWorkspaceItem(launcher)) }
            if (copy.getContents().isEmpty()) return false
            val grid = FolderGridOrganizer.createFolderGridOrganizer(launcher.deviceProfile).setFolderInfo(copy)
            copy.getContents().forEachIndexed { rank, item -> grid.updateRankAndPos(item, rank) }
            launcher.workspace.beginDragShared(icon, icon, launcher.appsView, copy, DragPreviewProvider(icon), DragOptions())
            return true
        }
    }
}
