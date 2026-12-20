/*
 * Copyright 2026, The Nova-parity fork contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.android.launcher3.util;

/**
 * Pure math for Nova-style subgrid (half-cell) positioning.
 *
 * <p>An item's position is a whole cell ({@code cellX}, {@code cellY}) plus a half-cell
 * offset ({@code subCellX}, {@code subCellY} in {0, 1}). In half-cell coordinates the
 * item's top-left corner is {@code (2*cellX + subCellX, 2*cellY + subCellY)} and it spans
 * {@code (2*spanX, 2*spanY)} half-cells, so an item shifted by half a cell straddles two
 * whole cells and blocks both halves.
 */
public final class SubgridMath {

    private SubgridMath() {
    }

    /** Clamps a sub-cell offset to {0, 1}. */
    public static int clampSub(int sub) {
        return Math.max(0, Math.min(1, sub));
    }

    /** Half-cell coordinate of a position's top-left corner on one axis. */
    public static int halfCoord(int cell, int sub) {
        return 2 * cell + clampSub(sub);
    }

    /** Whole-cell part of a half-cell coordinate. */
    public static int cellOfHalf(int half) {
        return half / 2;
    }

    /** Sub-cell part (0 or 1) of a half-cell coordinate. */
    public static int subOfHalf(int half) {
        return half % 2;
    }

    /**
     * Whether an item at the given half-cell position fits inside a grid of
     * {@code count} whole cells on this axis.
     */
    public static boolean fitsInGrid(int half, int span, int count) {
        return half >= 0 && span > 0 && half + 2 * span <= 2 * count;
    }

    /**
     * Number of whole cells an item covers on one axis, including the extra cell it
     * straddles when half-shifted. Used for conservative whole-cell occupancy.
     */
    public static int wholeCellsCovered(int span, int sub) {
        return span + (clampSub(sub) > 0 ? 1 : 0);
    }

    /**
     * Effective span in cells for a ceiling span plus half-cell adjustment
     * ({@code subSpan} 1 = half a cell narrower): {@code span - subSpan / 2}.
     */
    public static float effectiveSpan(int span, int subSpan) {
        return span - clampSub(subSpan) / 2f;
    }

    /** Span in half-cell units: {@code 2 * span - subSpan} (at least 1). */
    public static int halfSpan(int span, int subSpan) {
        return Math.max(1, 2 * span - clampSub(subSpan));
    }

    /** Ceiling whole-cell span for a span in half-cell units. */
    public static int spanOfHalfSpan(int halfSpan) {
        return Math.max(1, (halfSpan + 1) / 2);
    }

    /** Half-cell adjustment (0 or 1) for a span in half-cell units. */
    public static int subSpanOfHalfSpan(int halfSpan) {
        return halfSpan % 2 == 0 ? 0 : 1;
    }

    /**
     * Whole cells covered by an item with ceiling span {@code span}, half-cell
     * position offset {@code sub} and half-cell span adjustment {@code subSpan}.
     */
    public static int wholeCellsCovered(int span, int sub, int subSpan) {
        return span + (clampSub(sub) > clampSub(subSpan) ? 1 : 0);
    }

    /**
     * Whether two items overlap in half-cell space. Positions are half-cell top-left
     * coordinates; spans are whole-cell spans.
     */
    public static boolean overlapsHalf(int halfX1, int halfY1, int spanX1, int spanY1,
            int halfX2, int halfY2, int spanX2, int spanY2) {
        return halfX1 < halfX2 + 2 * spanX2 && halfX2 < halfX1 + 2 * spanX1
                && halfY1 < halfY2 + 2 * spanY2 && halfY2 < halfY1 + 2 * spanY1;
    }

    /**
     * Finds the first whole cell whose 2x2 half-cell block is free, scanning
     * row by row. {@code halfOccupied} is indexed {@code [halfX][halfY]} like
     * GridOccupancy.cells at half-cell resolution. Used to relocate/rescue
     * items (folders, orphaned folder contents) instead of deleting them.
     *
     * @return {@code cellY * countX + cellX}, or -1 if the screen is full.
     */
    public static int findFirstFreeWholeCell(boolean[][] halfOccupied, int countX, int countY) {
        for (int cellY = 0; cellY < countY; cellY++) {
            for (int cellX = 0; cellX < countX; cellX++) {
                boolean free = true;
                for (int dx = 0; dx < 2 && free; dx++) {
                    for (int dy = 0; dy < 2 && free; dy++) {
                        int halfX = 2 * cellX + dx;
                        int halfY = 2 * cellY + dy;
                        if (halfX < halfOccupied.length
                                && halfY < halfOccupied[halfX].length
                                && halfOccupied[halfX][halfY]) {
                            free = false;
                        }
                    }
                }
                if (free) {
                    return cellY * countX + cellX;
                }
            }
        }
        return -1;
    }

    /**
     * Snaps a drag center pixel to the nearest half-cell position on one axis.
     *
     * <p>Whole-cell snapping (see CellLayout.findNearestArea) places the item so its
     * center aligns with a cell center; here the center may also align halfway between
     * two cell centers. {@code padding} is the pixel offset of the first cell's left/top
     * edge, {@code cellSize} the cell size and {@code borderSpace} the spacing between
     * cells, so one whole-cell step is {@code cellSize + borderSpace} pixels.
     *
     * @return half-cell coordinate clamped to {@code [0, 2*(count - span)]}, or -1 if
     *         the item cannot fit in the grid at all.
     */
    public static int snapHalfCoordinate(int centerPixel, int padding, int cellSize,
            int borderSpace, int span, int count) {
        if (span <= 0 || span > count || cellSize <= 0) {
            return -1;
        }
        int step = cellSize + borderSpace;
        // Convert the item center to the equivalent top-left cell center, matching
        // findNearestArea's adjustment for multi-cell spans.
        float adjusted = centerPixel - step * (span - 1) / 2f;
        float cellsFromFirstCenter = (adjusted - padding - cellSize / 2f) / step;
        int half = Math.round(cellsFromFirstCenter * 2f);
        int maxHalf = 2 * (count - span);
        return Math.max(0, Math.min(maxHalf, half));
    }
}
