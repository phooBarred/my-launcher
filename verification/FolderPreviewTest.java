package com.android.launcher3.folder;

/** Check the actual release layout rule at different densities and directions. */
public final class FolderPreviewTest {
    private static void require(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    public static void main(String[] args) {
        require(ClippedFolderIconLayoutRule.MAX_NUM_ITEMS_IN_PREVIEW == 9);
        for (int size : new int[]{36, 60, 119, 132, 154, 192}) {
            for (boolean rtl : new boolean[]{false, true}) {
                var rule = new ClippedFolderIconLayoutRule();
                rule.init(size, 144, rtl);
                float lastX = 0;
                float lastY = 0;
                for (int i = 0; i < 9; i++) {
                    var item = rule.computePreviewItemDrawingParams(i, 9, null);
                    var sparse = rule.computePreviewItemDrawingParams(i, i + 1, null);
                    require(item.transX == sparse.transX && item.transY == sparse.transY);
                    float width = rule.getIconSize() * item.scale;
                    require(item.transX > 0 && item.transX + width < size);
                    require(item.transY > 0 && item.transY + width < size);
                    if (i % 3 != 0) {
                        require((item.transX - lastX) * (rtl ? -1 : 1) > width);
                        require(item.transY == lastY);
                    } else if (i > 0) {
                        require(item.transY > lastY + width);
                    }
                    lastX = item.transX;
                    lastY = item.transY;
                }
                var center = rule.computePreviewItemDrawingParams(4, 9, null);
                var overflow = rule.computePreviewItemDrawingParams(9, 10, null);
                require(center.transX == overflow.transX && center.transY == overflow.transY);
            }
        }
        System.out.println("Preview passed for six sizes, two directions, sparse and full grids");
    }
}
