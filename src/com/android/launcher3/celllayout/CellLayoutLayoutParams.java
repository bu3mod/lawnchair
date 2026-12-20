/*
 * Copyright (C) 2022 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.launcher3.celllayout;

import android.content.Context;
import android.graphics.Point;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.ViewDebug;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

/**
 * Represents the logic of where a view is in a CellLayout and its size
 */
public class CellLayoutLayoutParams extends ViewGroup.MarginLayoutParams {

    @ViewDebug.ExportedProperty
    private int mCellX;

    @ViewDebug.ExportedProperty
    private int mCellY;

    private int mTmpCellX;

    private int mTmpCellY;

    /** Sub-grid (half-cell) X offset within the cell: 0 or 1. */
    private int mSubCellX;

    /** Sub-grid (half-cell) Y offset within the cell: 0 or 1. */
    private int mSubCellY;

    private int mTmpSubCellX;

    private int mTmpSubCellY;

    /** Sub-grid (half-cell) span adjustment: 0 or 1 = half a cell narrower. */
    private int mSubSpanX;

    private int mSubSpanY;

    /**
     * Gridless free position normalized to the workspace (0..1); -1 = not free.
     * When set, it overrides cell/sub-cell coordinates for layout.
     */
    private float mNormX = -1f;

    private float mNormY = -1f;

    /**
     * Indicates that the temporary coordinates should be used to layout the items
     */
    public boolean useTmpCoords;

    /**
     * Number of cells spanned horizontally by the item.
     */
    @ViewDebug.ExportedProperty
    public int cellHSpan;

    /**
     * Number of cells spanned vertically by the item.
     */
    @ViewDebug.ExportedProperty
    public int cellVSpan;

    /**
     * Indicates whether the item will set its x, y, width and height parameters freely,
     * or whether these will be computed based on cellX, cellY, cellHSpan and cellVSpan.
     */
    public boolean isLockedToGrid = true;

    /**
     * Indicates whether this item can be reordered. Always true except in the case of the
     * the AllApps button and QSB place holder.
     */
    public boolean canReorder = true;

    // X coordinate of the view in the layout.
    @ViewDebug.ExportedProperty
    public int x;
    // Y coordinate of the view in the layout.
    @ViewDebug.ExportedProperty
    public int y;

    public boolean dropped;

    public CellLayoutLayoutParams(Context c, AttributeSet attrs) {
        super(c, attrs);
        cellHSpan = 1;
        cellVSpan = 1;
    }

    public CellLayoutLayoutParams(ViewGroup.LayoutParams source) {
        super(source);
        cellHSpan = 1;
        cellVSpan = 1;
    }

    public CellLayoutLayoutParams(CellLayoutLayoutParams source) {
        super(source);
        this.mCellX = source.getCellX();
        this.mCellY = source.getCellY();
        this.cellHSpan = source.cellHSpan;
        this.cellVSpan = source.cellVSpan;
        this.mTmpCellX = source.getTmpCellX();
        this.mTmpCellY = source.getTmpCellY();
        this.mSubCellX = source.getSubCellX();
        this.mSubCellY = source.getSubCellY();
        this.mTmpSubCellX = source.getTmpSubCellX();
        this.mTmpSubCellY = source.getTmpSubCellY();
        this.mSubSpanX = source.getSubSpanX();
        this.mSubSpanY = source.getSubSpanY();
        this.mNormX = source.getNormX();
        this.mNormY = source.getNormY();
        this.useTmpCoords = source.useTmpCoords;
    }

    public CellLayoutLayoutParams(int cellX, int cellY, int cellHSpan, int cellVSpan) {
        super(CellLayoutLayoutParams.MATCH_PARENT, CellLayoutLayoutParams.MATCH_PARENT);
        this.mCellX = cellX;
        this.mCellY = cellY;
        this.cellHSpan = cellHSpan;
        this.cellVSpan = cellVSpan;
    }

    /**
     * Updates the {@link CellLayoutLayoutParams} with the right measures using their
     * full/invariant device profile sizes.
     */
    public void setup(int cellWidth, int cellHeight, boolean invertHorizontally, int colCount,
            int rowCount, Point borderSpace) {
        setup(cellWidth, cellHeight, invertHorizontally, colCount, rowCount, 1.0f, 1.0f,
                borderSpace, null);
    }

    /**
     * Use this method, as opposed to {@link #setup(int, int, boolean, int, int, Point)},
     * if the view needs to be scaled.
     *
     * ie. In multi-window mode, we setup widgets so that they are measured and laid out
     * using their full/invariant device profile sizes.
     */
    public void setup(int cellWidth, int cellHeight, boolean invertHorizontally, int colCount,
            int rowCount, float cellScaleX, float cellScaleY, Point borderSpace,
            @Nullable Rect inset) {
        if (isLockedToGrid) {
            final int myCellHSpan = cellHSpan;
            final int myCellVSpan = cellVSpan;
            int myCellX = useTmpCoords ? getTmpCellX() : getCellX();
            int myCellY = useTmpCoords ? getTmpCellY() : getCellY();
            int mySubCellX = useTmpCoords ? getTmpSubCellX() : getSubCellX();
            int mySubCellY = useTmpCoords ? getTmpSubCellY() : getSubCellY();

            if (invertHorizontally) {
                // Mirror in half-cell coordinates, accounting for a possible
                // half-cell span adjustment.
                int halfX = 2 * colCount - (2 * myCellX + mySubCellX)
                        - (2 * cellHSpan - mSubSpanX);
                myCellX = Math.floorDiv(halfX, 2);
                mySubCellX = Math.floorMod(halfX, 2);
            }

            // Effective spans in half-cell steps: a subSpan of 1 makes the
            // item half a cell narrower than its ceiling span.
            float effSpanX = myCellHSpan - mSubSpanX / 2f;
            float effSpanY = myCellVSpan - mSubSpanY / 2f;
            float myCellWidth = (effSpanX * (cellWidth + borderSpace.x) - borderSpace.x)
                    / cellScaleX;
            float myCellHeight = (effSpanY * (cellHeight + borderSpace.y) - borderSpace.y)
                    / cellScaleY;

            width = Math.round(myCellWidth) - leftMargin - rightMargin;
            height = Math.round(myCellHeight) - topMargin - bottomMargin;
            boolean useFree = mNormX >= 0f && mNormY >= 0f
                    && (!useTmpCoords
                            || (getTmpCellX() == getCellX() && getTmpCellY() == getCellY()));
            if (useFree) {
                // Normalized to the workspace extent: independent of grid counts.
                float spanNormX = colCount > 0 ? effSpanX / colCount : 0f;
                float normX = invertHorizontally ? 1f - mNormX - spanNormX : mNormX;
                x = leftMargin + Math.round(normX * colCount * (cellWidth + borderSpace.x));
                y = topMargin + Math.round(mNormY * rowCount * (cellHeight + borderSpace.y));
            } else {
                x = leftMargin + (myCellX * cellWidth) + (myCellX * borderSpace.x)
                        + mySubCellX * (cellWidth + borderSpace.x) / 2;
                y = topMargin + (myCellY * cellHeight) + (myCellY * borderSpace.y)
                        + mySubCellY * (cellHeight + borderSpace.y) / 2;
            }

            if (inset != null) {
                x += inset.left;
                y += inset.top;
                width -= inset.left + inset.right;
                height -= inset.top + inset.bottom;
            }
        }
    }

    /**
     * Sets the position to the provided point
     */
    public void setCellXY(Point point) {
        setCellX(point.x);
        setCellY(point.y);
    }

    /**
     * @return the string representation of the position of the {@link CellLayoutLayoutParams}
     */
    public String toString() {
        return "(" + this.getCellX() + ", " + this.getCellY() + ")";
    }

    /**
     * Horizontal location of the item in the grid.
     */
    public int getCellX() {
        return mCellX;
    }

    public void setCellX(int cellX) {
        this.mCellX = cellX;
    }

    /**
     * Vertical location of the item in the grid.
     */
    public int getCellY() {
        return mCellY;
    }

    public void setCellY(int cellY) {
        this.mCellY = cellY;
    }

    /**
     * Temporary horizontal location of the item in the grid during reorder
     */
    public int getTmpCellX() {
        return mTmpCellX;
    }

    public void setTmpCellX(int tmpCellX) {
        this.mTmpCellX = tmpCellX;
    }

    /**
     * Temporary vertical location of the item in the grid during reorder
     */
    public int getTmpCellY() {
        return mTmpCellY;
    }

    public void setTmpCellY(int tmpCellY) {
        this.mTmpCellY = tmpCellY;
    }

    /** Sub-grid (half-cell) X offset within the cell: 0 or 1. */
    public int getSubCellX() {
        return mSubCellX;
    }

    public void setSubCellX(int subCellX) {
        this.mSubCellX = Math.max(0, Math.min(1, subCellX));
    }

    /** Sub-grid (half-cell) Y offset within the cell: 0 or 1. */
    public int getSubCellY() {
        return mSubCellY;
    }

    public void setSubCellY(int subCellY) {
        this.mSubCellY = Math.max(0, Math.min(1, subCellY));
    }

    public int getTmpSubCellX() {
        return mTmpSubCellX;
    }

    public void setTmpSubCellX(int tmpSubCellX) {
        this.mTmpSubCellX = Math.max(0, Math.min(1, tmpSubCellX));
    }

    public int getTmpSubCellY() {
        return mTmpSubCellY;
    }

    public void setTmpSubCellY(int tmpSubCellY) {
        this.mTmpSubCellY = Math.max(0, Math.min(1, tmpSubCellY));
    }

    /** Normalized free X (0..1), or -1 when not free-placed. */
    public float getNormX() {
        return mNormX;
    }

    public void setNormX(float normX) {
        this.mNormX = normX;
    }

    /** Normalized free Y (0..1), or -1 when not free-placed. */
    public float getNormY() {
        return mNormY;
    }

    public void setNormY(float normY) {
        this.mNormY = normY;
    }

    public int getSubSpanX() {
        return mSubSpanX;
    }

    public void setSubSpanX(int subSpanX) {
        this.mSubSpanX = Math.max(0, Math.min(1, subSpanX));
    }

    public int getSubSpanY() {
        return mSubSpanY;
    }

    public void setSubSpanY(int subSpanY) {
        this.mSubSpanY = Math.max(0, Math.min(1, subSpanY));
    }

    /** Effective horizontal span in cells, in half-cell steps. */
    public float effectiveSpanX() {
        return cellHSpan - mSubSpanX / 2f;
    }

    /** Effective vertical span in cells, in half-cell steps. */
    public float effectiveSpanY() {
        return cellVSpan - mSubSpanY / 2f;
    }

    public boolean hasFreePosition() {
        return mNormX >= 0f && mNormY >= 0f;
    }

    /** Effective normalized left edge (free, or cell/sub-cell converted). */
    public float effectiveNormX(int countX) {
        if (mNormX >= 0f) {
            return mNormX;
        }
        return countX > 0 ? (getCellX() + getSubCellX() / 2f) / countX : 0f;
    }

    /** Effective normalized top edge (free, or cell/sub-cell converted). */
    public float effectiveNormY(int countY) {
        if (mNormY >= 0f) {
            return mNormY;
        }
        return countY > 0 ? (getCellY() + getSubCellY() / 2f) / countY : 0f;
    }
}
