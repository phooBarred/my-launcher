package com.mylauncher;

import static com.android.launcher3.allapps.BaseAllAppsAdapter.VIEW_TYPE_MASK_ICON;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Process;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.Bundle;
import androidx.recyclerview.widget.RecyclerView;
import com.android.launcher3.DeviceProfile;
import com.android.launcher3.views.ActivityContext;
import com.android.launcher3.allapps.AllAppsRecyclerView;
import com.android.launcher3.allapps.BaseAllAppsAdapter;
import com.android.launcher3.allapps.BaseAllAppsAdapter.AdapterItem;
import com.mylauncher.preferences.PreferenceChangeListener;
import com.mylauncher.preferences.PreferenceManager;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/** Pages the existing adapter in reading order. Profile headers occupy a whole row. */
public final class DrawerPages extends RecyclerView.LayoutManager {
    private final ActivityContext activity;
    private final RecyclerView list;
    private final float density;
    private final ArrayList<Integer> starts = new ArrayList<>();
    private int[] slots = new int[0];
    private int offset, previousWidth, columns, rows, gridHeight, pending = -1;
    private int dragStart;
    private final PreferenceManager prefs;
    private DrawerOrder order;
    // Display indices include holes. RecyclerView positions always address real, bound items.
    private int[] positions = new int[0];
    private boolean extraPage;
    private boolean wasCustom;
    private final PreferenceChangeListener modeChanged = () -> scrollToPosition(0);
    private int personalLimit;
    private final Rect drop = new Rect();
    private final Paint outline = new Paint(Paint.ANTI_ALIAS_FLAG);

    private DrawerPages(RecyclerView list, ActivityContext activity) {
        this.activity = activity;
        this.list = list;
        density = list.getResources().getDisplayMetrics().density;
        prefs = PreferenceManager.getInstance(list.getContext());
        outline.setStyle(Paint.Style.STROKE);
        outline.setStrokeWidth(2 * density);
        outline.setColor(0xff43c9ad);
    }

    public static void install(RecyclerView list, ActivityContext activity) {
        DrawerPages pages = new DrawerPages(list, activity);
        list.setLayoutManager(pages);
        list.setOnFlingListener(new RecyclerView.OnFlingListener() {
            @Override public boolean onFling(int vx, int vy) {
                int direction = Integer.signum(vx) * pages.sign();
                pages.snap(pages.dragStart + direction);
                return true;
            }
        });
        list.addItemDecoration(new RecyclerView.ItemDecoration() {
            final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void onDrawOver(Canvas canvas, RecyclerView rv, RecyclerView.State state) {
                pages.drawDots(canvas, dot);
                if (!pages.drop.isEmpty()) {
                    Rect box = pages.drop;
                    canvas.drawRoundRect(box.left, box.top, box.right, box.bottom,
                            16 * pages.density, 16 * pages.density, pages.outline);
                }
            }
        });
    }

    private int sign() { return getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1; }
    private int page() { return Math.round((float) offset / Math.max(1, getWidth())); }
    private int clamp(int page) { return Math.max(0, Math.min(starts.size() - 1, page)); }
    public int firstPosition() {
        if (starts.isEmpty() || page() == 0) return 0;
        for (int i = starts.get(clamp(page())); i < positions.length; i++) {
            if (positions[i] >= 0) return positions[i];
        }
        return 0;
    }

    public boolean isCustom() {
        return prefs.getDrawerList().get() && prefs.getCustomDrawer().get();
    }

    public void setCustom(boolean custom) {
        if (custom == isCustom()) return;
        if (custom && prefs.getDrawerSlots().get().isEmpty()) {
            DrawerOrder initial = readOrder(new HashMap<>());
            if (initial != null) prefs.getDrawerSlots().set(initial.encode());
        }
        prefs.getCustomDrawer().set(custom);
    }

    public void clean() {
        if (order == null || !isCustom() || list.hasPendingAdapterUpdates()) return;
        order.clean();
        prefs.getDrawerSlots().set(order.encode());
        requestLayout();
    }

    // Only the personal icon section is movable. Leave headers, work and Private Space alone.
    private DrawerOrder readOrder(Map<String, Integer> indices) {
        List<AdapterItem> items = ((AllAppsRecyclerView) list).getApps().getAdapterItems();
        ArrayList<String> keys = new ArrayList<>();
        for (AdapterItem item : items) {
            String key;
            if (item.viewType == BaseAllAppsAdapter.VIEW_TYPE_FOLDER && item.folderInfo.drawerId > 0) {
                key = "folder:" + item.folderInfo.drawerId;
            } else if (item.viewType == BaseAllAppsAdapter.VIEW_TYPE_ICON
                    && Process.myUserHandle().equals(item.itemInfo.user)) {
                key = item.itemInfo.toComponentKey().toString();
            } else {
                break;
            }
            if (indices.put(key, keys.size()) != null) return null;
            keys.add(key);
        }
        if (keys.isEmpty()) return null;
        return new DrawerOrder(prefs.getDrawerSlots().get(), keys);
    }

    private void arrange(int count) {
        Map<String, Integer> indices = new HashMap<>();
        order = isCustom() ? readOrder(indices) : null;
        if (order == null || indices.size() > count) {
            order = null;
            positions = new int[count];
            for (int i = 0; i < count; i++) positions[i] = i;
            return;
        }
        int capacity = columns * rows;
        int end = ((order.size() + capacity - 1) / capacity) * capacity;
        boolean hasProfiles = indices.size() != count;
        personalLimit = hasProfiles ? order.size() : end + (extraPage ? capacity : 0);
        int displaySize = hasProfiles ? order.size() : personalLimit;
        positions = new int[displaySize + count - indices.size()];
        for (int i = 0; i < displaySize; i++) {
            positions[i] = indices.getOrDefault(order.at(i), -1);
        }
        for (int i = indices.size(); i < count; i++) positions[displaySize++] = i;
    }

    /** Input coordinates are relative to the recycler. */
    public int target(int x, int y, boolean show) {
        int width = getWidth() - getPaddingLeft() - getPaddingRight();
        int left = x - getPaddingLeft();
        int top = y - getPaddingTop();
        if (order == null || width <= 0 || offset != page() * getWidth()
                || left < 0 || left >= width || top < 0 || top >= gridHeight) return -1;
        int column = left * columns / width;
        int row = top * rows / gridHeight;
        int slot = (page() * rows + row) * columns + (sign() > 0 ? column : columns - 1 - column);
        if (slot >= personalLimit) return -1;
        if (show) {
            drop.set(getPaddingLeft() + column * width / columns, getPaddingTop() + row * gridHeight / rows,
                    getPaddingLeft() + (column + 1) * width / columns, getPaddingTop() + (row + 1) * gridHeight / rows);
            drop.inset(Math.round(3 * density), Math.round(6 * density));
            list.invalidate();
        }
        return slot;
    }

    public void clearTarget() {
        if (!drop.isEmpty()) {
            drop.setEmpty();
            list.invalidate();
        }
    }

    public void move(String key, int slot) {
        if (order == null || !isCustom() || list.hasPendingAdapterUpdates()) return;
        if (order.move(key, slot, personalLimit)) {
            prefs.getDrawerSlots().set(order.encode());
            requestLayout();
        }
    }

    // Capture the target before Room publishes the new membership. Replace that icon if
    // filed apps are hidden, leaving the source slot free until the user cleans up.
    public IntConsumer prepareGroup(String key, String other) {
        if (order == null || !prefs.getFolderApps().get()) return id -> {};
        String saved = prefs.getDrawerSlots().get();
        String snapshot = order.encode();
        return id -> {
            if (!prefs.getDrawerSlots().get().equals(saved) || !isCustom()) return;
            prefs.getDrawerSlots().set(DrawerOrder.group(snapshot, key, other, id));
            requestLayout();
        };
    }

    public void endMove() {
        clearTarget();
        if (extraPage) {
            extraPage = false;
            requestLayout();
        }
    }

    @Override public RecyclerView.LayoutParams generateDefaultLayoutParams() {
        return new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    @Override public void onAttachedToWindow(RecyclerView view) {
        super.onAttachedToWindow(view);
        prefs.getCustomDrawer().addListener(modeChanged);
        requestLayout();
    }
    @Override public void onDetachedFromWindow(RecyclerView view, RecyclerView.Recycler recycler) {
        prefs.getCustomDrawer().removeListener(modeChanged);
        super.onDetachedFromWindow(view, recycler);
    }
    @Override public boolean canScrollHorizontally() { return starts.size() > 1; }
    @Override public int computeHorizontalScrollOffset(RecyclerView.State state) { return offset; }
    @Override public int computeHorizontalScrollRange(RecyclerView.State state) { return starts.size() * getWidth(); }
    @Override public int computeHorizontalScrollExtent(RecyclerView.State state) { return getWidth(); }
    @Override public void scrollToPosition(int position) {
        pending = Math.max(0, position);
        requestLayout();
    }
    @Override public void smoothScrollToPosition(RecyclerView view, RecyclerView.State state, int position) {
        snap(pageFor(position));
    }
    private int pageFor(int position) {
        if (position == 0 && order == null) return 0;
        for (int i = 0; i < positions.length; i++) {
            if (positions[i] == position) return pageForDisplay(i);
        }
        return 0;
    }
    private int pageForDisplay(int index) {
        int page = 0;
        while (page + 1 < starts.size() && starts.get(page + 1) <= index) page++;
        return page;
    }
    @Override public void onLayoutChildren(RecyclerView.Recycler recycler, RecyclerView.State state) {
        if (state.isPreLayout()) return;
        DeviceProfile dp = activity.getDeviceProfile();
        int anchor = starts.isEmpty() ? 0 :
                starts.get(clamp(Math.round(offset / (float) Math.max(previousWidth, 1))));
        int requested = pending;
        if (wasCustom != isCustom()) {
            wasCustom = isCustom();
            requested = 0;
        }
        previousWidth = getWidth();
        pending = -1;
        columns = Math.max(1, dp.numShownAllAppsColumns);
        gridHeight = Math.max(1, getHeight() - getPaddingTop() - getPaddingBottom() - Math.round(26 * density));
        rows = Math.max(1, Math.min(6, gridHeight / Math.max(1, dp.allAppsCellHeightPx)));
        starts.clear();
        arrange(state.getItemCount());
        slots = new int[positions.length];
        int cell = 0;
        for (int i = 0; i < slots.length; i++) {
            boolean full = positions[i] >= 0
                    && (list.getAdapter().getItemViewType(positions[i]) & VIEW_TYPE_MASK_ICON) == 0;
            if (full && cell % columns != 0) cell += columns - cell % columns;
            if (cell % (rows * columns) == 0) starts.add(i);
            slots[i] = cell % (rows * columns);
            cell += full ? columns : 1;
        }
        offset = (requested < 0 ? pageForDisplay(anchor)
                : requested == 0 ? 0 : pageFor(requested)) * getWidth();
        fill(recycler);
    }
    private void fill(RecyclerView.Recycler recycler) {
        // Recycle views that leave the viewport while scrolling, including on canceled swipes.
        detachAndScrapAttachedViews(recycler);
        int w = getWidth();
        if (w <= 0) return;
        int available = w - getPaddingLeft() - getPaddingRight();
        for (int p = offset / w; p < starts.size() && p * w < offset + w; p++) {
            int end = p + 1 == starts.size() ? slots.length : starts.get(p + 1);
            for (int i = starts.get(p); i < end; i++) {
                if (positions[i] < 0) continue;
                View v = recycler.getViewForPosition(positions[i]);
                addView(v);
                boolean full = (list.getAdapter().getItemViewType(positions[i]) & VIEW_TYPE_MASK_ICON) == 0;
                int r = slots[i] / columns;
                int c = full ? 0 : sign() > 0 ? slots[i] % columns : columns - slots[i] % columns - 1;
                int x = getPaddingLeft() + sign() * (p * w - offset) + c * available / columns;
                int y = getPaddingTop() + r * gridHeight / rows;
                int width = full ? available : (c + 1) * available / columns - c * available / columns;
                int height = gridHeight / rows;
                v.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
                layoutDecorated(v, x, y, x + width, y + height);
            }
        }
    }
    @Override public int scrollHorizontallyBy(int dx, RecyclerView.Recycler recycler, RecyclerView.State state) {
        int old = offset;
        offset = Math.max(0, Math.min(offset + sign() * dx, (starts.size() - 1) * getWidth()));
        if (offset != old) {
            // Translate during the gesture. Bind only when the visible page range changes.
            int width = Math.max(1, getWidth());
            if (old / width != offset / width || (old + width - 1) / width != (offset + width - 1) / width) {
                fill(recycler);
            } else {
                offsetChildrenHorizontal((old - offset) * sign());
            }
            list.invalidate();
        }
        return sign() * (offset - old);
    }
    @Override public void onScrollStateChanged(int state) {
        if (state == RecyclerView.SCROLL_STATE_DRAGGING) dragStart = page();
        if (state == RecyclerView.SCROLL_STATE_IDLE) snap(page());
    }
    public void turn(int direction, boolean arranging) {
        int next = page() + sign() * direction;
        if (arranging && order != null && next == starts.size() && !extraPage
                && personalLimit == positions.length) {
            extraPage = true;
            requestLayout();
            list.postDelayed(() -> {
                if (extraPage) snap(next);
            }, 90);
        } else {
            snap(next);
        }
    }
    private void snap(int index) {
        int dx = sign() * (clamp(index) * getWidth() - offset);
        if (dx != 0) list.smoothScrollBy(dx, 0);
    }
    @Override public boolean performAccessibilityAction(RecyclerView.Recycler recycler, RecyclerView.State state,
            int action, Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ||
                action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) {
            int target = clamp(page() + (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD ? 1 : -1));
            if (target == page()) return false;
            snap(target);
            return true;
        }
        return super.performAccessibilityAction(recycler, state, action, args);
    }
    private void drawDots(Canvas canvas, Paint dot) {
        int count = starts.size();
        if (count < 2) return;
        float step = Math.min(14 * density, (getWidth() - 32 * density) / count);
        float y = getPaddingTop() + gridHeight + 13 * density;
        for (int i = 0; i < count; i++) {
            float x = getWidth() / 2f + sign() * (i - (count - 1) * .5f) * step;
            float radius = Math.min(step * .34f, density * (i == page() ? 4 : 2.8f));
            dot.setColor(0x66000000);
            canvas.drawCircle(x, y, radius + density, dot);
            dot.setColor(i == page() ? 0xff3779bf : 0x99ffffff);
            canvas.drawCircle(x, y, radius, dot);
        }
    }
}
