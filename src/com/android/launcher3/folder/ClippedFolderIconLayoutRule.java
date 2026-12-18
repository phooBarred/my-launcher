package com.android.launcher3.folder;

/** A fixed grid keeps existing mini-icons still when the next app is added. */
public class ClippedFolderIconLayoutRule {
    private static final int GRID = 3;
    public static final int MAX_NUM_ITEMS_IN_PREVIEW = GRID * GRID;
    // DeviceProfile also uses this for workspace spacing and drag bounds.
    public static final float ICON_OVERLAP_FACTOR = 1.125f;
    public static final int EXIT_INDEX = -2;
    public static final int ENTER_INDEX = -3;

    private float mStep;
    private float mCenter;
    private float mIconSize;
    private float mScale;
    private boolean mIsRtl;

    public void init(int availableSpace, float intrinsicIconSize, boolean rtl) {
        float tile = availableSpace * .27f;
        mStep = availableSpace * .29f;
        mCenter = (availableSpace - tile) / 2f;
        mIconSize = intrinsicIconSize;
        mScale = tile / intrinsicIconSize;
        mIsRtl = rtl;
    }

    public PreviewItemDrawingParams computePreviewItemDrawingParams(int index, int curNumItems,
            PreviewItemDrawingParams params) {
        int column = 1;
        int row = 1;
        if (index == EXIT_INDEX || index == ENTER_INDEX) {
            column = GRID;
            row = index == EXIT_INDEX ? 0 : GRID - 1;
        } else if (index >= 0 && index < MAX_NUM_ITEMS_IN_PREVIEW) {
            column = index % GRID;
            row = index / GRID;
        }
        // Overflow drops animate to the center of the folder.
        float x = mCenter + (column - 1) * (mIsRtl ? -mStep : mStep);
        float y = mCenter + (row - 1) * mStep;
        if (params == null) return new PreviewItemDrawingParams(x, y, mScale);
        params.update(x, y, mScale);
        return params;
    }

    public float scaleForItem(int numItems) {
        return mScale;
    }

    public float getIconSize() {
        return mIconSize;
    }
}
