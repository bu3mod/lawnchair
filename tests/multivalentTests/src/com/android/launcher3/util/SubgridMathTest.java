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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Unit tests for {@link SubgridMath} (Nova-style half-cell positioning).
 */
@SmallTest
@RunWith(AndroidJUnit4.class)
public class SubgridMathTest {

    @Test
    public void testHalfCoordRoundTrip() {
        assertEquals(0, SubgridMath.halfCoord(0, 0));
        assertEquals(1, SubgridMath.halfCoord(0, 1));
        assertEquals(5, SubgridMath.halfCoord(2, 1));
        assertEquals(2, SubgridMath.cellOfHalf(5));
        assertEquals(1, SubgridMath.subOfHalf(5));
        assertEquals(0, SubgridMath.subOfHalf(4));
        // Out-of-range sub offsets are clamped.
        assertEquals(1, SubgridMath.clampSub(7));
        assertEquals(0, SubgridMath.clampSub(-3));
    }

    @Test
    public void testFitsInGrid() {
        // 4-column grid, 1-span item: half positions 0..6 fit, 7 does not
        // (a half-shifted item cannot sit in the last column).
        assertTrue(SubgridMath.fitsInGrid(6, 1, 4));
        assertFalse(SubgridMath.fitsInGrid(7, 1, 4));
        assertFalse(SubgridMath.fitsInGrid(-1, 1, 4));
        // 2-span widget in 4 columns: half positions 0..4 fit.
        assertTrue(SubgridMath.fitsInGrid(4, 2, 4));
        assertFalse(SubgridMath.fitsInGrid(5, 2, 4));
    }

    @Test
    public void testWholeCellsCovered() {
        assertEquals(1, SubgridMath.wholeCellsCovered(1, 0));
        assertEquals(2, SubgridMath.wholeCellsCovered(1, 1));
        assertEquals(3, SubgridMath.wholeCellsCovered(2, 1));
    }

    @Test
    public void testOverlapsHalf() {
        // Whole-cell neighbours do not overlap.
        assertFalse(SubgridMath.overlapsHalf(0, 0, 1, 1, 2, 0, 1, 1));
        // A half-shifted item straddles into the next cell and blocks it.
        assertTrue(SubgridMath.overlapsHalf(1, 0, 1, 1, 2, 0, 1, 1));
        // ...but two half-shifted items can sit side by side.
        assertFalse(SubgridMath.overlapsHalf(1, 0, 1, 1, 3, 0, 1, 1));
        // Vertical straddle.
        assertTrue(SubgridMath.overlapsHalf(0, 1, 1, 1, 0, 2, 1, 1));
        assertFalse(SubgridMath.overlapsHalf(0, 1, 1, 1, 0, 3, 1, 1));
        // Widget (2x2 at half offset) vs icon in its straddled corner.
        assertTrue(SubgridMath.overlapsHalf(1, 1, 2, 2, 4, 4, 1, 1));
        assertFalse(SubgridMath.overlapsHalf(1, 1, 2, 2, 5, 5, 1, 1));
    }

    @Test
    public void testFindFirstFreeWholeCell() {
        // 4x2 grid at half-cell resolution: cells are 8x4 half-cells.
        boolean[][] occupied = new boolean[10][6];
        assertEquals(0, SubgridMath.findFirstFreeWholeCell(occupied, 4, 2));
        // Occupy whole cell (0,0).
        occupied[0][0] = occupied[1][0] = occupied[0][1] = occupied[1][1] = true;
        assertEquals(1, SubgridMath.findFirstFreeWholeCell(occupied, 4, 2));
        // A half-shifted item straddling into cell (1,0) blocks that whole cell:
        // it occupies half-cells x=3..4, so cell (1,0)'s block x=2..3 is not free.
        occupied[3][0] = true;
        assertEquals(2, SubgridMath.findFirstFreeWholeCell(occupied, 4, 2));
        // Fill the rest of the first row; next free cell is (0,1) -> 4.
        for (int x = 4; x < 8; x++) {
            occupied[x][0] = true;
        }
        assertEquals(4, SubgridMath.findFirstFreeWholeCell(occupied, 4, 2));
        // Full screen -> -1.
        for (int x = 0; x < 8; x++) {
            for (int y = 0; y < 4; y++) {
                occupied[x][y] = true;
            }
        }
        assertEquals(-1, SubgridMath.findFirstFreeWholeCell(occupied, 4, 2));
    }

    @Test
    public void testSnapHalfCoordinate() {
        // padding=0, cell=100, border=0, span=1, count=4: cell centers at 50,150,250,350.
        assertEquals(0, SubgridMath.snapHalfCoordinate(50, 0, 100, 0, 1, 4));
        assertEquals(1, SubgridMath.snapHalfCoordinate(100, 0, 100, 0, 1, 4));
        assertEquals(2, SubgridMath.snapHalfCoordinate(150, 0, 100, 0, 1, 4));
        assertEquals(3, SubgridMath.snapHalfCoordinate(200, 0, 100, 0, 1, 4));
        assertEquals(6, SubgridMath.snapHalfCoordinate(350, 0, 100, 0, 1, 4));
        // Clamped at both ends; never beyond the last whole cell.
        assertEquals(0, SubgridMath.snapHalfCoordinate(-500, 0, 100, 0, 1, 4));
        assertEquals(6, SubgridMath.snapHalfCoordinate(10000, 0, 100, 0, 1, 4));
        // Border space: step = 110, centers at 50, 160, 270, 380; halfway = 105.
        assertEquals(1, SubgridMath.snapHalfCoordinate(105, 0, 100, 10, 1, 4));
        assertEquals(2, SubgridMath.snapHalfCoordinate(160, 0, 100, 10, 1, 4));
        // Padding shifts everything.
        assertEquals(0, SubgridMath.snapHalfCoordinate(70, 20, 100, 0, 1, 4));
        assertEquals(1, SubgridMath.snapHalfCoordinate(120, 20, 100, 0, 1, 4));
        // 2-span widget: center aligns between two cells for whole positions.
        assertEquals(0, SubgridMath.snapHalfCoordinate(100, 0, 100, 0, 2, 4));
        assertEquals(1, SubgridMath.snapHalfCoordinate(150, 0, 100, 0, 2, 4));
        assertEquals(4, SubgridMath.snapHalfCoordinate(300, 0, 100, 0, 2, 4));
        // Item larger than the grid cannot be placed.
        assertEquals(-1, SubgridMath.snapHalfCoordinate(50, 0, 100, 0, 5, 4));
    }

    @Test
    public void testHalfSpan() {
        // Effective span: ceiling span minus half a cell when subSpan is 1.
        assertEquals(2.0f, SubgridMath.effectiveSpan(2, 0), 0f);
        assertEquals(2.5f, SubgridMath.effectiveSpan(3, 1), 0f);
        assertEquals(0.5f, SubgridMath.effectiveSpan(1, 1), 0f);
        // Half-span round trip.
        for (int half = 1; half <= 12; half++) {
            assertEquals(half, SubgridMath.halfSpan(
                    SubgridMath.spanOfHalfSpan(half), SubgridMath.subSpanOfHalfSpan(half)));
        }
        // Whole cells covered with a half-cell span adjustment.
        assertEquals(3, SubgridMath.wholeCellsCovered(3, 0, 1));
        assertEquals(3, SubgridMath.wholeCellsCovered(3, 1, 1));
        assertEquals(4, SubgridMath.wholeCellsCovered(3, 1, 0));
        assertEquals(1, SubgridMath.wholeCellsCovered(1, 1, 1));
    }
}
