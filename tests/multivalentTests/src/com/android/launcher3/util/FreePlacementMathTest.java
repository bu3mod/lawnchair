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

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.filters.SmallTest;

import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Unit tests for {@link FreePlacementMath} (gridless normalized placement,
 * alignment snapping without grid targets, equal-spacing distribution).
 */
@SmallTest
@RunWith(AndroidJUnit4.class)
public class FreePlacementMathTest {

    private static final float EPS = 0.001f;

    @Test
    public void testIsFree() {
        assertTrue(FreePlacementMath.isFree(0f));
        assertTrue(FreePlacementMath.isFree(0.25f));
        assertFalse(FreePlacementMath.isFree(-1f));
        assertFalse(FreePlacementMath.isFree(-0.5f));
    }

    @Test
    public void testMigrationConversion() {
        // v3 fractional cell 2.5 on a 5-column grid -> norm 0.5, and back.
        assertEquals(0.5f, FreePlacementMath.cellFloatToNorm(2.5f, 5), EPS);
        assertEquals(2.5f, FreePlacementMath.normToCellFloat(0.5f, 5), EPS);
        assertEquals(0f, FreePlacementMath.cellFloatToNorm(0f, 4), EPS);
        assertEquals(-1f, FreePlacementMath.normToCellFloat(-1f, 5), EPS);
        // Same norm under a different grid count is a different cell float:
        // the stored norm (visual fraction) does not change with grid size.
        assertEquals(3f, FreePlacementMath.normToCellFloat(0.5f, 6), EPS);
    }

    @Test
    public void testClampNorm() {
        assertEquals(0f, FreePlacementMath.clampNorm(-0.2f, 0.2f), EPS);
        assertEquals(0.8f, FreePlacementMath.clampNorm(0.95f, 0.2f), EPS);
        assertEquals(0.6f, FreePlacementMath.clampNorm(0.95f, 0.4f), EPS);
        assertEquals(0.25f, FreePlacementMath.clampNorm(0.25f, 0.2f), EPS);
        assertEquals(0f, FreePlacementMath.clampNorm(0.5f, 1.2f), EPS);
    }

    @Test
    public void testPixelCenterToNormRoundTrip() {
        // Extent 550px (5 * 110), padding 20, item 100px: center of the
        // item whose left edge is norm 0.4 (220px into extent) is
        // 20 + 220 + 50 = 290px.
        float norm = FreePlacementMath.pixelCenterToNorm(290, 20, 550, 100, 0.2f);
        assertEquals(0.4f, norm, EPS);
        assertEquals(20 + 220, FreePlacementMath.normToPixel(norm, 20, 550), EPS);
        // Clamped at both workspace edges.
        assertEquals(0f, FreePlacementMath.pixelCenterToNorm(-500, 20, 550, 100, 0.2f), EPS);
        assertEquals(0.8f, FreePlacementMath.pixelCenterToNorm(5000, 20, 550, 100, 0.2f), EPS);
    }

    @Test
    public void testWholeCellsCoveredAndApproxCell() {
        assertEquals(1, FreePlacementMath.wholeCellsCovered(0.4f, 5, 1));
        assertEquals(2, FreePlacementMath.wholeCellsCovered(0.5f, 5, 1));
        assertEquals(2, FreePlacementMath.wholeCellsCovered(0.4f, 5, 2));
        assertEquals(3, FreePlacementMath.wholeCellsCovered(0.45f, 5, 2));
        assertEquals(2, FreePlacementMath.approxCell(0.45f, 5));
        assertEquals(4, FreePlacementMath.approxCell(0.99f, 5));
        assertEquals(0, FreePlacementMath.approxCell(-1f, 5));
    }

    @Test
    public void testAlignmentTargetsExcludeGrid() {
        // No other items: ONLY workspace left/right/center. Grid column
        // centers/edges for 5 columns (0.1, 0.2, 0.3, ...) must be absent.
        float[] targets = FreePlacementMath.alignmentTargets(0.2f, new float[0], new float[0]);
        assertEquals(3, targets.length);
        assertEquals(0f, targets[0], EPS);
        assertEquals(0.8f, targets[1], EPS);
        assertEquals(0.4f, targets[2], EPS);
        for (float t : targets) {
            assertTrue(Math.abs(t - 0.1f) > EPS);
            assertTrue(Math.abs(t - 0.2f) > EPS);
            assertTrue(Math.abs(t - 0.3f) > EPS);
            assertTrue(Math.abs(t - 0.6f) > EPS);
        }
        // With one other item: its left/right/center alignment only.
        targets = FreePlacementMath.alignmentTargets(0.2f,
                new float[] {0.33f}, new float[] {0.2f});
        assertEquals(6, targets.length);
        assertEquals(0.33f, targets[3], EPS);
        assertEquals(0.33f, targets[4], EPS);
        assertEquals(0.33f, targets[5], EPS);
    }

    @Test
    public void testFindFirstFreeNormPosition() {
        // Empty page: top-left.
        float[] pos = FreePlacementMath.findFirstFreeNormPosition(0.2f, 0.2f, new float[0][]);
        assertEquals(0f, pos[0], EPS);
        assertEquals(0f, pos[1], EPS);
        // One item at top-left: next free spot is right of it.
        pos = FreePlacementMath.findFirstFreeNormPosition(0.2f, 0.2f,
                new float[][] {{0f, 0f, 0.2f, 0.2f}});
        assertEquals(0.2f, pos[0], EPS);
        assertEquals(0f, pos[1], EPS);
        // Full page: null (caller falls back to center offset).
        assertNull(FreePlacementMath.findFirstFreeNormPosition(0.6f, 0.6f,
                new float[][] {{0f, 0f, 1f, 1f}}));
        float[] fallback = FreePlacementMath.centerOffsetPosition(0.2f, 0.2f, 0);
        assertTrue(fallback[0] >= 0f && fallback[0] <= 0.8f);
        assertTrue(fallback[1] >= 0f && fallback[1] <= 0.8f);
    }

    @Test
    public void testSnapToNearest() {
        float[] candidates = {0f, 0.3f, 0.6f};
        assertEquals(0.3f, FreePlacementMath.snapToNearest(0.32f, candidates, 0.036f), EPS);
        assertEquals(0.36f, FreePlacementMath.snapToNearest(0.36f, candidates, 0.036f), EPS);
        assertEquals(0.4f, FreePlacementMath.snapToNearest(0.4f, new float[0], 0.036f), EPS);
    }

    @Test
    public void testNearestIndex() {
        float[] candidates = {0.1f, 0.5f, 0.9f};
        assertEquals(1, FreePlacementMath.nearestIndex(0.42f, candidates));
        assertEquals(0, FreePlacementMath.nearestIndex(0f, candidates));
        assertEquals(2, FreePlacementMath.nearestIndex(1f, candidates));
    }

    @Test
    public void testEqualGapCandidatesNormalized() {
        // Items at 0 and 0.8 (span 0.2): equal gaps put span-0.2 item at 0.4.
        float[] result = FreePlacementMath.equalGapCandidates(0.2f,
                new float[] {0f, 0.8f}, new float[] {0.2f, 0.2f});
        boolean found = false;
        for (float c : result) {
            if (Math.abs(c - 0.4f) < EPS) found = true;
        }
        assertTrue(found);
        assertEquals(0, FreePlacementMath.equalGapCandidates(0.2f,
                new float[] {0f}, new float[] {0.2f}).length);
    }

    @Test
    public void testDistributeEqualGapsNormalized() {
        assertArrayEquals(new float[] {0f, 0.4f, 0.8f},
                FreePlacementMath.distributeEqualGaps(
                        new float[] {0f, 0.24f, 0.8f},
                        new float[] {0.2f, 0.2f, 0.2f}), EPS);
        assertArrayEquals(new float[] {0f, 0.6f},
                FreePlacementMath.distributeEqualGaps(
                        new float[] {0f, 0.6f}, new float[] {0.2f, 0.2f}), EPS);
    }

    // Screenshot arrangement (2026-12-19): three icons in a row, centers at
    // ~0.28/0.47/0.60 of the width, visual span ~0.12, so visual starts are
    // 0.22/0.41/0.54 with unequal gaps 0.07 (left) and 0.01 (right).
    private static final float SHOT_SPAN = 0.12f;
    private static final float SHOT_ROW_Y = 0.40f;
    // 48dp snap / 64dp release on a ~360dp-wide workspace, in normalized units.
    private static final float SHOT_THRESHOLD = 48f / 360f;
    private static final float SHOT_RELEASE = 64f / 360f;

    @Test
    public void testEqualSnapBetweenScreenshot() {
        // Dragging the middle icon: others at starts 0.22 and 0.54.
        FreePlacementMath.EqualGapSnap[] snaps = FreePlacementMath.equalGapSnaps(SHOT_SPAN,
                new float[] {0.22f, 0.54f}, new float[] {SHOT_SPAN, SHOT_SPAN},
                new float[] {SHOT_ROW_Y, SHOT_ROW_Y}, SHOT_ROW_Y, 0.1f);
        FreePlacementMath.EqualGapSnap chosen = FreePlacementMath.chooseEqualGapSnap(snaps,
                0.41f, SHOT_THRESHOLD, Float.NaN, SHOT_RELEASE);
        // Equal gaps: middle start 0.38 (center 0.44), gaps 0.04/0.04.
        assertEquals(0.38f, chosen.position, EPS);
        assertFalse(chosen.extension);
        assertEquals(SHOT_ROW_Y, chosen.crossCenter, EPS);
        assertEquals(chosen.gap1End - chosen.gap1Start,
                chosen.gap2End - chosen.gap2Start, EPS);
        assertEquals(0.04f, chosen.gap1End - chosen.gap1Start, EPS);
    }

    @Test
    public void testEqualSnapExtensionScreenshot() {
        // Dragging the rightmost icon: others at starts 0.22 and 0.41,
        // existing gap 0.07. Extension target start 0.60 (center 0.66),
        // within the 48dp threshold of its current start 0.54.
        FreePlacementMath.EqualGapSnap[] snaps = FreePlacementMath.equalGapSnaps(SHOT_SPAN,
                new float[] {0.22f, 0.41f}, new float[] {SHOT_SPAN, SHOT_SPAN},
                new float[] {SHOT_ROW_Y, SHOT_ROW_Y}, SHOT_ROW_Y, 0.1f);
        FreePlacementMath.EqualGapSnap chosen = FreePlacementMath.chooseEqualGapSnap(snaps,
                0.54f, SHOT_THRESHOLD, Float.NaN, SHOT_RELEASE);
        assertEquals(0.60f, chosen.position, EPS);
        assertTrue(chosen.extension);
        assertEquals(0.07f, chosen.gap1End - chosen.gap1Start, EPS);
        assertEquals(0.07f, chosen.gap2End - chosen.gap2Start, EPS);

        // Dragging the leftmost icon leftward: others at 0.41/0.54 with the
        // small 0.01 gap; extension target start 0.28 (center 0.34).
        snaps = FreePlacementMath.equalGapSnaps(SHOT_SPAN,
                new float[] {0.41f, 0.54f}, new float[] {SHOT_SPAN, SHOT_SPAN},
                new float[] {SHOT_ROW_Y, SHOT_ROW_Y}, SHOT_ROW_Y, 0.1f);
        chosen = FreePlacementMath.chooseEqualGapSnap(snaps, 0.22f, SHOT_THRESHOLD,
                Float.NaN, SHOT_RELEASE);
        assertEquals(0.28f, chosen.position, EPS);
        assertTrue(chosen.extension);
    }

    @Test
    public void testEqualSnapColumnEquivalent() {
        // Same arrangement rotated: column centers x=0.40, starts on Y.
        FreePlacementMath.EqualGapSnap[] snaps = FreePlacementMath.equalGapSnaps(SHOT_SPAN,
                new float[] {0.22f, 0.54f}, new float[] {SHOT_SPAN, SHOT_SPAN},
                new float[] {0.40f, 0.40f}, 0.40f, 0.1f);
        FreePlacementMath.EqualGapSnap chosen = FreePlacementMath.chooseEqualGapSnap(snaps,
                0.41f, SHOT_THRESHOLD, Float.NaN, SHOT_RELEASE);
        assertEquals(0.38f, chosen.position, EPS);
        assertEquals(0.40f, chosen.crossCenter, EPS);
    }

    @Test
    public void testEqualSnapHysteresisAndThreshold() {
        FreePlacementMath.EqualGapSnap[] snaps = FreePlacementMath.equalGapSnaps(SHOT_SPAN,
                new float[] {0.22f, 0.41f}, new float[] {SHOT_SPAN, SHOT_SPAN},
                new float[] {SHOT_ROW_Y, SHOT_ROW_Y}, SHOT_ROW_Y, 0.1f);
        // Raw 0.75 is beyond the 48dp snap threshold from 0.60: no snap.
        assertNull(FreePlacementMath.chooseEqualGapSnap(snaps, 0.75f, SHOT_THRESHOLD,
                Float.NaN, SHOT_RELEASE));
        // But once active at 0.60, the 64dp release threshold keeps it.
        FreePlacementMath.EqualGapSnap held = FreePlacementMath.chooseEqualGapSnap(snaps,
                0.75f, SHOT_THRESHOLD, 0.60f, SHOT_RELEASE);
        assertEquals(0.60f, held.position, EPS);
        // Beyond release it lets go.
        assertNull(FreePlacementMath.chooseEqualGapSnap(snaps, 0.80f, SHOT_THRESHOLD,
                0.60f, SHOT_RELEASE));
    }

    @Test
    public void testEqualSnapBandTolerance() {
        // Dragged center within ~0.6 item height of the row: candidates exist
        // and carry the row center for cross-axis alignment.
        FreePlacementMath.EqualGapSnap[] snaps = FreePlacementMath.equalGapSnaps(SHOT_SPAN,
                new float[] {0.22f, 0.41f}, new float[] {SHOT_SPAN, SHOT_SPAN},
                new float[] {SHOT_ROW_Y, SHOT_ROW_Y}, SHOT_ROW_Y + 0.08f, 0.1f);
        assertTrue(snaps.length > 0);
        // Far from the row: no equal-gap candidates.
        snaps = FreePlacementMath.equalGapSnaps(SHOT_SPAN,
                new float[] {0.22f, 0.41f}, new float[] {SHOT_SPAN, SHOT_SPAN},
                new float[] {SHOT_ROW_Y, SHOT_ROW_Y}, SHOT_ROW_Y + 0.25f, 0.1f);
        assertEquals(0, snaps.length);
    }

    @Test
    public void testEqualSnapDifferingSizes() {
        // Edge-to-edge gaps with differing spans: items 0..0.1 and 0.5..0.7,
        // dragged span 0.1 sits at 0.25 with 0.15 gaps on both sides.
        FreePlacementMath.EqualGapSnap[] snaps = FreePlacementMath.equalGapSnaps(0.1f,
                new float[] {0f, 0.5f}, new float[] {0.1f, 0.2f},
                new float[] {0.5f, 0.5f}, 0.5f, 0.1f);
        FreePlacementMath.EqualGapSnap chosen = FreePlacementMath.chooseEqualGapSnap(snaps,
                0.27f, SHOT_THRESHOLD, Float.NaN, SHOT_RELEASE);
        assertEquals(0.25f, chosen.position, EPS);
        assertEquals(0.15f, chosen.gap1End - chosen.gap1Start, EPS);
        assertEquals(0.15f, chosen.gap2End - chosen.gap2Start, EPS);
    }

    @Test
    public void testEqualSnapExtensionIntoExistingItemFiltered() {
        // Already-equal row at starts 0.22/0.41/0.60: extending the first
        // pair rightward would land exactly on the third icon (0.60) and
        // must be filtered; extending the last pair gives 0.79.
        FreePlacementMath.EqualGapSnap[] snaps = FreePlacementMath.equalGapSnaps(SHOT_SPAN,
                new float[] {0.22f, 0.41f, 0.60f},
                new float[] {SHOT_SPAN, SHOT_SPAN, SHOT_SPAN},
                new float[] {SHOT_ROW_Y, SHOT_ROW_Y, SHOT_ROW_Y}, SHOT_ROW_Y, 0.1f);
        boolean foundExtension = false;
        for (FreePlacementMath.EqualGapSnap snap : snaps) {
            assertTrue(Math.abs(snap.position - 0.60f) > EPS);
            if (Math.abs(snap.position - 0.79f) < EPS) foundExtension = true;
        }
        assertTrue(foundExtension);
    }

    @Test
    public void testDistributeScreenshotRow() {
        // Popup command on the screenshot row: ends fixed, middle moves to
        // start 0.38 so both visible gaps are 0.04.
        assertArrayEquals(new float[] {0.22f, 0.38f, 0.54f},
                FreePlacementMath.distributeEqualGaps(
                        new float[] {0.22f, 0.41f, 0.54f},
                        new float[] {SHOT_SPAN, SHOT_SPAN, SHOT_SPAN}), EPS);
    }

    @Test
    public void testSameBand() {
        assertTrue(FreePlacementMath.sameBand(0.5f, 0.58f, 0.12f));
        assertFalse(FreePlacementMath.sameBand(0.5f, 0.7f, 0.12f));
    }
}
