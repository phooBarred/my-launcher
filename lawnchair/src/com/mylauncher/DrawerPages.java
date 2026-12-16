package com.mylauncher;

import static com.android.launcher3.allapps.BaseAllAppsAdapter.VIEW_TYPE_MASK_ICON;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.os.Bundle;
import androidx.recyclerview.widget.RecyclerView;
import com.android.launcher3.DeviceProfile;
import com.android.launcher3.views.ActivityContext;
import java.util.ArrayList;

/** Pages the existing adapter in reading order. Profile headers occupy a whole row. */
public final class DrawerPages extends RecyclerView.LayoutManager {
    private final ActivityContext activity;
    private final RecyclerView list;
    private final float density;
    private final ArrayList<Integer> starts = new ArrayList<>();
    private int[] slots = new int[0];
    private int offset, previousWidth, columns, rows, gridHeight, pending = -1;
    private int dragStart;

    private DrawerPages(RecyclerView list, ActivityContext activity) {
        this.activity = activity;
        this.list = list;
        density = list.getResources().getDisplayMetrics().density;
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
            }
        });
    }

    private int sign() { return getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? -1 : 1; }
    private int page() { return Math.round((float) offset / Math.max(1, getWidth())); }
    private int clamp(int page) { return Math.max(0, Math.min(starts.size() - 1, page)); }
    public int firstPosition() { return starts.isEmpty() ? 0 : starts.get(clamp(page())); }

    @Override public RecyclerView.LayoutParams generateDefaultLayoutParams() {
        return new RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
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
        int page = 0;
        while (page + 1 < starts.size() && starts.get(page + 1) <= position) page++;
        return page;
    }
    @Override public void onLayoutChildren(RecyclerView.Recycler recycler, RecyclerView.State state) {
        if (state.isPreLayout()) return;
        DeviceProfile dp = activity.getDeviceProfile();
        int anchor = pending >= 0 ? pending : starts.isEmpty() ? 0 :
                starts.get(clamp(Math.round(offset / (float) Math.max(previousWidth, 1))));
        previousWidth = getWidth();
        pending = -1;
        columns = Math.max(1, dp.numShownAllAppsColumns);
        gridHeight = Math.max(1, getHeight() - getPaddingTop() - getPaddingBottom() - Math.round(26 * density));
        rows = Math.max(1, Math.min(6, gridHeight / Math.max(1, dp.allAppsCellHeightPx)));
        starts.clear();
        slots = new int[state.getItemCount()];
        int cell = 0;
        for (int i = 0; i < slots.length; i++) {
            boolean full = (list.getAdapter().getItemViewType(i) & VIEW_TYPE_MASK_ICON) == 0;
            if (full && cell % columns != 0) cell += columns - cell % columns;
            if (cell % (rows * columns) == 0) starts.add(i);
            slots[i] = cell % (rows * columns);
            cell += full ? columns : 1;
        }
        offset = pageFor(anchor) * getWidth();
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
                View v = recycler.getViewForPosition(i);
                addView(v);
                boolean full = (list.getAdapter().getItemViewType(i) & VIEW_TYPE_MASK_ICON) == 0;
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
    public void turn(int direction) { snap(page() + sign() * direction); }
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
