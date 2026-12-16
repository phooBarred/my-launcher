package com.android.launcher3.folder;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import com.android.launcher3.DeviceProfile;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherFiles;
import com.android.launcher3.R;
import com.android.launcher3.pageindicators.PageIndicatorDots;
import com.android.launcher3.views.BaseDragLayer;
import com.android.launcher3.util.SystemUiController;
import com.mylauncher.theme.color.ColorOption;
import com.mylauncher.FolderActions;
import com.patrykmichalik.opto.core.PreferenceExtensionsKt;

/** A phone portrait presentation of the standard Folder and its original paged drag targets. */
final class ExpandedFolder {
    private final Folder folder;
    private final PageIndicatorDots dots;
    private final GradientDrawable panel;
    private final GradientDrawable swatch = new GradientDrawable();
    private final TextView add, color;
    private final float density;
    private final boolean dark;
    private final SharedPreferences prefs;
    private final int baseColor;
    private int panelTop, panelBottom, side, inset, titleY, button, titleHeight;
    int width, height;

    static boolean supports(Folder f) {
        DeviceProfile dp = f.mActivityContext.getDeviceProfile();
        return f.mActivityContext instanceof Launcher && !dp.isTablet && !dp.isLandscape
                && dp.heightPx >= 530 * f.getResources().getDisplayMetrics().density;
    }

    ExpandedFolder(Folder f, PageIndicatorDots indicator, GradientDrawable background) {
        folder = f;
        dots = indicator;
        panel = background;
        density = f.getResources().getDisplayMetrics().density;
        dark = (f.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        prefs = f.getContext().getSharedPreferences(LauncherFiles.SHARED_PREFERENCES_KEY, Context.MODE_PRIVATE);
        boolean useDefault = PreferenceExtensionsKt.firstBlocking(f.preferenceManager2.getFolderColor())
                == ColorOption.Default.INSTANCE;
        baseColor = useDefault || panel.getColor() == null
                ? (dark ? 0xff1d1d1f : Color.WHITE) : panel.getColor().getDefaultColor();
        ((ViewGroup) dots.getParent()).removeView(dots);
        folder.addView(dots);
        int foreground = dark ? 0xfffafafa : 0xff1c2026;
        dots.setPaintColor(foreground);
        f.setClipToPadding(false);
        f.mContent.setPadding(0, 0, 0, 0);
        f.mFolderName.setPadding(0, 0, 0, 0);
        f.mFolderName.setTextColor(foreground);
        f.mFolderName.setHintTextColor(dark ? 0xffb6bac2 : 0xff515661);
        f.mFooter.setPadding(0, 0, 0, 0);
        add = action(R.string.folder_add_apps);
        add.setText("+");
        add.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 36);
        add.setTextColor(foreground);
        add.setOnClickListener(v -> FolderActions.addApps(folder));
        color = action(R.string.folder_choose_tint);
        swatch.setShape(GradientDrawable.OVAL);
        swatch.setSize(dp(23), dp(23));
        swatch.setStroke(dp(1), dark ? 0xffa3a5aa : 0xff777b80);
        color.setCompoundDrawablesWithIntrinsicBounds(null, swatch, null, null);
        color.setPadding(0, dp(12), 0, 0);
        color.setOnClickListener(v -> FolderActions.chooseTint(folder, prefs, key(), this::refreshColor));
    }

    private TextView action(int description) {
        TextView button = new TextView(folder.getContext());
        button.setContentDescription(folder.getResources().getString(description));
        button.setGravity(Gravity.CENTER);
        button.setIncludeFontPadding(false);
        button.setFocusable(true);
        button.setBackgroundResource(android.R.drawable.list_selector_background);
        folder.addView(button);
        return button;
    }

    private int dp(float value) { return Math.round(value * density); }
    private String key() {
        return folder.isInAppDrawer() ? "drawer_tint_" + folder.mInfo.drawerId : "home_tint_" + folder.mInfo.id;
    }

    private void refreshColor() {
        int tint = prefs.getInt(key(), 0);
        int fill = tint == 0 ? baseColor : androidx.core.graphics.ColorUtils.blendARGB(
                dark ? 0xff19191d : 0xffffffff, tint, dark ? .31f : .21f);
        swatch.setColor(tint == 0 ? (dark ? 0xff45464a : 0xffe4e5ea) : tint);
        panel.setColor(fill);
        folder.invalidate();
    }

    void restoreBars() {
        ((Launcher) folder.mActivityContext).getSystemUiController()
                .updateUiState(SystemUiController.UI_STATE_FOLDER, 0);
    }

    void prepare() {
        ((Launcher) folder.mActivityContext).getSystemUiController()
                .updateUiState(SystemUiController.UI_STATE_FOLDER, !dark);
        refreshColor();
        boolean locked = !folder.isInAppDrawer() &&
                PreferenceExtensionsKt.firstBlocking(folder.preferenceManager2.getLockHomeScreen());
        add.setVisibility(locked ? View.GONE : View.VISIBLE);
        folder.mFolderName.setEnabled(!locked);
        folder.mFolderName.setTextSize(TypedValue.COMPLEX_UNIT_SP,
                folder.mFolderName.length() > 11 ? 25 : 38);
        // Fit unusually long names without changing the saved title or the user's text scale.
        float space = .82f * folder.mActivityContext.getDeviceProfile().widthPx;
        float measured = folder.mFolderName.getPaint().measureText(folder.mFolderName.getText().toString());
        if (measured > space) {
            folder.mFolderName.setTextSize(TypedValue.COMPLEX_UNIT_PX,
                    Math.max(dp(18), folder.mFolderName.getTextSize() * space / measured));
        }
        folder.mFolderName.setTranslationX(0);
        panel.setCornerRadius(dp(24));
        // Keep rank and the saved compact grid separate from the presentation of an open folder.
        DeviceProfile profile = folder.mActivityContext.getDeviceProfile();
        int minRow = Math.max(profile.allAppsIconSizePx, profile.folderChildIconSizePx)
                + 2 * Math.max(profile.folderChildTextSizePx,
                Math.round(profile.allAppsIconTextSizePx)) + dp(14);
        folder.mContent.useFixedGrid(4, Math.max(2, Math.min(4, Math.round(profile.heightPx * .56f) / minRow)));
    }

    void position(BaseDragLayer.LayoutParams lp, BaseDragLayer layer) {
        DeviceProfile profile = folder.mActivityContext.getDeviceProfile();
        width = layer.getWidth() > 0 ? layer.getWidth() : profile.widthPx;
        height = layer.getHeight() > 0 ? layer.getHeight() : profile.heightPx;
        Rect safe = profile.getInsets();
        lp.width = width;
        lp.height = height;
        lp.x = lp.y = 0;
        side = Math.max(Math.max(safe.left, safe.right), Math.round(.058f * width));
        inset = side + Math.round(.025f * width);
        panelBottom = Math.min(Math.round(.895f * height), height - safe.bottom - dp(38));
        button = dp(48);
        titleHeight = Math.max(dp(58), folder.mFolderName.getLineHeight() + dp(8));
        panelTop = Math.max(safe.top + titleHeight + button, Math.round(.326f * height));
        titleY = Math.max(safe.top, Math.min(Math.round(.18f * height) - titleHeight / 2,
                panelTop - button - titleHeight));
        folder.setPadding(inset, panelTop, inset, height - panelBottom);
        panel.setBounds(side, panelTop, width - side, panelBottom);
    }

    boolean ready() { return width > 0 && height > 0; }

    private static int exact(int size) { return View.MeasureSpec.makeMeasureSpec(size, View.MeasureSpec.EXACTLY); }

    void measure() {
        int w = width - inset * 2;
        int h = panelBottom - panelTop;
        folder.mContent.setFixedSize(w, h);
        folder.mContent.measure(exact(w), exact(h));
        folder.mFooter.measure(exact(w), exact(titleHeight));
        dots.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.AT_MOST), exact(dp(36)));
        add.measure(exact(button), exact(button));
        color.measure(exact(button), exact(button));
    }

    void layout() {
        folder.mContent.layout(inset, panelTop, width - inset, panelBottom);
        folder.mFooter.layout(inset, titleY, width - inset, titleY + titleHeight);
        int x = (width - dots.getMeasuredWidth()) / 2;
        dots.layout(x, panelBottom, x + dots.getMeasuredWidth(), panelBottom + dots.getMeasuredHeight());
        int right = folder.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? inset + button * 2 : width - inset;
        color.layout(right - button, panelTop - button, right, panelTop);
        add.layout(right - 2 * button, panelTop - button, right - button, panelTop);
    }

    boolean contains(BaseDragLayer layer, MotionEvent event) {
        return layer.isEventOverView(folder.mContent, event) || layer.isEventOverView(folder.mFolderName, event)
                || layer.isEventOverView(color, event) || (add.isShown() && layer.isEventOverView(add, event));
    }

    void restrictDrop(Rect bounds) {
        bounds.set(bounds.left + side, bounds.top + panelTop, bounds.right - side, bounds.top + panelBottom);
    }

    void drawBackdrop(Canvas canvas) {
        canvas.drawColor(dark ? 0xff2b2b2d : 0xffe9ebef);
    }

    AnimatorSet animation(boolean opening) {
        AnimatorSet set = new AnimatorSet();
        set.play(ObjectAnimator.ofFloat(folder, View.ALPHA, opening ? 0f : 1f, opening ? 1f : 0f));
        set.setDuration(opening ? 180 : 130);
        return set;
    }
}
