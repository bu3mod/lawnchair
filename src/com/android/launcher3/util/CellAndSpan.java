package com.android.launcher3.util;

/**
 * Base class which represents an area on the grid.
 */
public class CellAndSpan {

    /**
     * Indicates the X position of the associated cell.
     */
    public int cellX = -1;

    /**
     * Indicates the Y position of the associated cell.
     */
    public int cellY = -1;

    /** Sub-grid (half-cell) X offset within {@link #cellX}: 0 or 1. */
    public int subCellX = 0;

    /** Sub-grid (half-cell) Y offset within {@link #cellY}: 0 or 1. */
    public int subCellY = 0;

    /**
     * Indicates the X cell span.
     */
    public int spanX = 1;

    /**
     * Indicates the Y cell span.
     */
    public int spanY = 1;

    /** Sub-grid (half-cell) span adjustment: 0 or 1 = half a cell narrower. */
    public int subSpanX = 0;

    public int subSpanY = 0;

    public CellAndSpan() {
    }

    public void copyFrom(CellAndSpan copy) {
        cellX = copy.cellX;
        cellY = copy.cellY;
        subCellX = copy.subCellX;
        subCellY = copy.subCellY;
        spanX = copy.spanX;
        spanY = copy.spanY;
        subSpanX = copy.subSpanX;
        subSpanY = copy.subSpanY;
    }

    public CellAndSpan(int cellX, int cellY, int spanX, int spanY) {
        this(cellX, cellY, 0, 0, spanX, spanY);
    }

    public CellAndSpan(int cellX, int cellY, int subCellX, int subCellY, int spanX, int spanY) {
        this.cellX = cellX;
        this.cellY = cellY;
        this.subCellX = subCellX;
        this.subCellY = subCellY;
        this.spanX = spanX;
        this.spanY = spanY;
    }

    public String toString() {
        return "(" + cellX + "+" + subCellX + "/2, " + cellY + "+" + subCellY + "/2: "
                + spanX + ", " + spanY + ")";
    }
}
