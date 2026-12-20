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
 * Pure math for gridless free placement (nova-v4, equal-gap snap nova-v5).
 *
 * <p>A free position is normalized to the workspace: {@code normX}/{@code normY}
 * are the item top-left edge as a fraction (0..1) of the workspace pitch
 * extent on that axis. The position therefore does not depend on the grid
 * row/column counts: changing the grid size does not move free items.
 * {@code -1} means "not free-placed" (whole/half-cell position instead).
 * Item size still derives from its whole-cell span, so the normalized span
 * on an axis is {@code span / count}.
 */
public final class FreePlacementMath {

    /** Sentinel for "not free-placed". */
    public static final float NOT_FREE = -1f;

    private FreePlacementMath() {
    }

    public static boolean isFree(float norm) {
        return norm >= 0f;
    }

    /** Normalized span of a whole-cell span on an axis with {@code count} cells. */
    public static float spanNorm(int span, int count) {
        return count > 0 ? (float) span / count : 0f;
    }

    /** Normalized span of a fractional (half-cell step) span. */
    public static float spanNorm(float span, int count) {
        return count > 0 ? span / count : 0f;
    }

    /** Converts a legacy fractional-cell position (v3 freeX/freeY) to normalized. */
    public static float cellFloatToNorm(float cellFloat, int count) {
        return count > 0 ? cellFloat / count : NOT_FREE;
    }

    /** Converts a normalized position back to fractional cells (legacy mirror). */
    public static float normToCellFloat(float norm, int count) {
        return isFree(norm) ? norm * count : NOT_FREE;
    }

    /** Clamps a normalized position so the item stays inside the workspace. */
    public static float clampNorm(float norm, float spanNorm) {
        float max = Math.max(0f, 1f - spanNorm);
        return Math.max(0f, Math.min(max, norm));
    }

    /**
     * Converts a drag-center pixel on one axis to a normalized top-left
     * position. {@code padding} is the pixel offset of the workspace extent
     * start; {@code extent} is the workspace pitch extent in pixels
     * (count * (cellSize + borderSpace)); {@code itemSizePx} is the dragged
     * item pixel size on this axis.
     */
    public static float pixelCenterToNorm(float centerPixel, float padding, float extent,
            float itemSizePx, float spanNorm) {
        if (extent <= 0f) {
            return 0f;
        }
        float norm = (centerPixel - padding - itemSizePx / 2f) / extent;
        return clampNorm(norm, spanNorm);
    }

    /** Pixel offset of a normalized position top-left edge on one axis. */
    public static float normToPixel(float norm, float padding, float extent) {
        return padding + norm * extent;
    }

    /** Whole cells covered by a free-placed item, for conservative occupancy. */
    public static int wholeCellsCovered(float norm, int count, int span) {
        return wholeCellsCovered(norm, count, (float) span);
    }

    /** Whole cells covered by a free-placed item with fractional span. */
    public static int wholeCellsCovered(float norm, int count, float span) {
        if (!isFree(norm) || count <= 0) {
            return (int) Math.ceil(span);
        }
        float cellFloat = norm * count;
        int first = (int) Math.floor(cellFloat);
        int last = (int) Math.ceil(cellFloat + span - 1e-4f);
        return Math.max(1, last - first);
    }

    /** Approximate whole cell containing a normalized position. */
    public static int approxCell(float norm, int count) {
        if (!isFree(norm) || count <= 0) {
            return 0;
        }
        return Math.max(0, Math.min(count - 1, (int) Math.floor(norm * count)));
    }

    /**
     * Snap targets on one axis in gridless mode: ONLY the workspace edges and
     * center plus other items centers/edges. Deliberately contains no grid
     * row/column targets (nova-v4 acceptance: no grid snapping).
     *
     * @param spanNorm dragged item normalized span
     * @param starts other items normalized starts on this axis
     * @param spans other items normalized spans on this axis
     */
    public static float[] alignmentTargets(float spanNorm, float[] starts, float[] spans) {
        float[] targets = new float[3 + starts.length * 3];
        targets[0] = 0f;
        targets[1] = Math.max(0f, 1f - spanNorm);
        targets[2] = Math.max(0f, (1f - spanNorm) / 2f);
        for (int i = 0; i < starts.length; i++) {
            targets[3 + i * 3] = starts[i];
            targets[3 + i * 3 + 1] = starts[i] + spans[i] - spanNorm;
            targets[3 + i * 3 + 2] = starts[i] + spans[i] / 2f - spanNorm / 2f;
        }
        return targets;
    }

    /**
     * First visually free normalized position for a new item, scanning
     * candidate rows (0 and existing bottom edges) top-to-bottom and
     * candidate columns (0 and existing right edges) left-to-right.
     * Existing rects are {@code [normX, normY, spanNormX, spanNormY]}.
     *
     * @return {@code [normX, normY]}, or null when nothing fits without overlap
     */
    public static float[] findFirstFreeNormPosition(float spanNormX, float spanNormY,
            float[][] rects) {
        java.util.TreeSet<Float> candX = new java.util.TreeSet<>();
        java.util.TreeSet<Float> candY = new java.util.TreeSet<>();
        candX.add(0f);
        candY.add(0f);
        for (float[] r : rects) {
            candX.add(r[0] + r[2]);
            candY.add(r[1] + r[3]);
        }
        float maxX = Math.max(0f, 1f - spanNormX);
        float maxY = Math.max(0f, 1f - spanNormY);
        for (float y : candY) {
            if (y > maxY + 1e-4f) {
                continue;
            }
            for (float x : candX) {
                if (x > maxX + 1e-4f) {
                    continue;
                }
                boolean overlaps = false;
                for (float[] r : rects) {
                    if (x < r[0] + r[2] - 1e-4f && x + spanNormX > r[0] + 1e-4f
                            && y < r[1] + r[3] - 1e-4f && y + spanNormY > r[1] + 1e-4f) {
                        overlaps = true;
                        break;
                    }
                }
                if (!overlaps) {
                    return new float[]{Math.min(x, maxX), Math.min(y, maxY)};
                }
            }
        }
        return null;
    }

    /** Offset-from-center fallback position for a new item on a full page. */
    public static float[] centerOffsetPosition(float spanNormX, float spanNormY, int salt) {
        float step = 0.04f;
        float x = (1f - spanNormX) / 2f + (salt % 5 - 2) * step;
        float y = (1f - spanNormY) / 2f + (salt % 3 - 1) * step;
        return new float[]{clampNorm(x, spanNormX), clampNorm(y, spanNormY)};
    }

    /**
     * Snaps {@code value} to the nearest of {@code targets} when within
     * {@code threshold}; otherwise returns {@code value} unchanged.
     */
    public static float snapToNearest(float value, float[] targets, float threshold) {
        float best = value;
        float bestDist = threshold;
        for (float target : targets) {
            float dist = Math.abs(target - value);
            if (dist <= bestDist) {
                bestDist = dist;
                best = target;
            }
        }
        return best;
    }

    /** Index of the target nearest to {@code value}, or -1 when there are none. */
    public static int nearestIndex(float value, float[] targets) {
        int best = -1;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < targets.length; i++) {
            float dist = Math.abs(targets[i] - value);
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return best;
    }

    /**
     * One equal-gap snap candidate on one axis (nova-v5). {@code position}
     * is the dragged item start (visual edge) that makes the two gaps in
     * {@code [gap1Start, gap1End]} and {@code [gap2Start, gap2End]} equal.
     * {@code crossCenter} is the row/column center to align to on the
     * cross axis. {@code extension} is true when the candidate repeats an
     * existing pair gap beyond the end of the pair, false when it sits
     * between the pair. Coordinates are unit-agnostic (normalized visual
     * coordinates in gridless mode; visual spans, not cell spans, so items
     * placed closer than one cell pitch still produce candidates).
     */
    public static final class EqualGapSnap {
        public final float position;
        public final float crossCenter;
        public final float gap1Start;
        public final float gap1End;
        public final float gap2Start;
        public final float gap2End;
        public final boolean extension;

        EqualGapSnap(float position, float crossCenter, float gap1Start, float gap1End,
                float gap2Start, float gap2End, boolean extension) {
            this.position = position;
            this.crossCenter = crossCenter;
            this.gap1Start = gap1Start;
            this.gap1End = gap1End;
            this.gap2Start = gap2Start;
            this.gap2End = gap2End;
            this.extension = extension;
        }
    }

    /**
     * Equal-gap snap candidates on one axis: between each adjacent pair of
     * items in approximately the same row/column band, and extending the
     * pair gap beyond either end of the pair. Only items whose cross-axis
     * center is within {@code crossTolerance} of {@code draggedCrossCenter}
     * take part. Gaps are measured edge-to-edge from the given (visual)
     * starts/spans, so differing item sizes work; slightly negative gaps
     * (items closer than their visual span) still produce candidates.
     * Candidates that would substantially overlap another band item, or
     * fall outside {@code [0, 1 - span]}, are dropped.
     */
    public static EqualGapSnap[] equalGapSnaps(float span, float[] starts, float[] spans,
            float[] crossCenters, float draggedCrossCenter, float crossTolerance) {
        java.util.ArrayList<Integer> band = new java.util.ArrayList<>();
        for (int i = 0; i < starts.length; i++) {
            float cross = i < crossCenters.length ? crossCenters[i] : draggedCrossCenter;
            if (sameBand(draggedCrossCenter, cross, crossTolerance)) {
                band.add(i);
            }
        }
        band.sort((a, b) -> Float.compare(starts[a], starts[b]));
        java.util.ArrayList<EqualGapSnap> out = new java.util.ArrayList<>();
        float minGap = -0.25f * span;
        for (int k = 0; k + 1 < band.size(); k++) {
            int a = band.get(k);
            int b = band.get(k + 1);
            float aStart = starts[a];
            float aEnd = aStart + spans[a];
            float bStart = starts[b];
            float bEnd = bStart + spans[b];
            float crossA = a < crossCenters.length ? crossCenters[a] : draggedCrossCenter;
            float crossB = b < crossCenters.length ? crossCenters[b] : draggedCrossCenter;
            float crossCenter = (crossA + crossB) / 2f;
            // Between the pair: equal gaps on both sides.
            float betweenGap = (bStart - aEnd - span) / 2f;
            if (betweenGap >= minGap) {
                float pos = aEnd + betweenGap;
                addEqualGapSnap(out, span, starts, spans, band, new EqualGapSnap(pos,
                        crossCenter, aEnd, pos, pos + span, bStart, false));
            }
            // Extension: repeat the pair gap beyond either end.
            float pairGap = bStart - aEnd;
            if (pairGap >= minGap) {
                float rightPos = bEnd + pairGap;
                addEqualGapSnap(out, span, starts, spans, band, new EqualGapSnap(rightPos,
                        crossCenter, aEnd, bStart, bEnd, rightPos, true));
                float leftPos = aStart - span - pairGap;
                addEqualGapSnap(out, span, starts, spans, band, new EqualGapSnap(leftPos,
                        crossCenter, leftPos + span, aStart, aEnd, bStart, true));
            }
        }
        return out.toArray(new EqualGapSnap[0]);
    }

    private static void addEqualGapSnap(java.util.ArrayList<EqualGapSnap> out, float span,
            float[] starts, float[] spans, java.util.ArrayList<Integer> band,
            EqualGapSnap candidate) {
        if (candidate.position < -1e-4f || candidate.position > 1f - span + 1e-4f) {
            return;
        }
        for (int i : band) {
            float overlap = Math.min(candidate.position + span, starts[i] + spans[i])
                    - Math.max(candidate.position, starts[i]);
            if (overlap > 0.25f * Math.min(span, spans[i])) {
                return;
            }
        }
        for (EqualGapSnap existing : out) {
            if (Math.abs(existing.position - candidate.position) <= 1e-4f
                    && Math.abs(existing.crossCenter - candidate.crossCenter) <= 1e-4f) {
                return;
            }
        }
        out.add(candidate);
    }

    /**
     * Chooses the equal-gap snap for a raw dragged position: the nearest
     * candidate within {@code threshold}, except that an already-active
     * snap (identified by {@code activePosition}, NaN when none) is kept
     * until the raw position moves beyond the larger
     * {@code releaseThreshold} (hysteresis, so the snap does not flicker).
     *
     * @return the chosen snap, or null when nothing snaps
     */
    public static EqualGapSnap chooseEqualGapSnap(EqualGapSnap[] snaps, float rawPosition,
            float threshold, float activePosition, float releaseThreshold) {
        if (!Float.isNaN(activePosition)) {
            for (EqualGapSnap snap : snaps) {
                if (Math.abs(snap.position - activePosition) <= 1e-4f
                        && Math.abs(rawPosition - snap.position) <= releaseThreshold) {
                    return snap;
                }
            }
        }
        EqualGapSnap best = null;
        float bestDist = threshold;
        for (EqualGapSnap snap : snaps) {
            float dist = Math.abs(snap.position - rawPosition);
            if (dist <= bestDist) {
                bestDist = dist;
                best = snap;
            }
        }
        return best;
    }

    /**
     * Equal-gap snap candidate positions on one axis (unit-agnostic; used
     * with normalized coordinates in gridless mode).
     */
    public static float[] equalGapCandidates(float span, float[] starts, float[] spans) {
        EqualGapSnap[] snaps = equalGapSnaps(span, starts, spans, new float[0], 0f,
                Float.MAX_VALUE);
        float[] result = new float[snaps.length];
        for (int i = 0; i < snaps.length; i++) {
            result[i] = snaps[i].position;
        }
        return result;
    }

    /**
     * Distributes items with equal gaps between them, keeping the first
     * item start and the last item end fixed. Inputs sorted by start.
     */
    public static float[] distributeEqualGaps(float[] starts, float[] spans) {
        int n = starts.length;
        float[] result = starts.clone();
        if (n < 3) {
            return result;
        }
        float firstStart = starts[0];
        float lastEnd = starts[n - 1] + spans[n - 1];
        float totalSpan = 0f;
        for (float span : spans) {
            totalSpan += span;
        }
        float gap = (lastEnd - firstStart - totalSpan) / (n - 1);
        float pos = firstStart;
        for (int i = 0; i < n; i++) {
            result[i] = pos;
            pos += spans[i] + gap;
        }
        return result;
    }

    /** Whether two centers are in approximately the same row/column band. */
    public static boolean sameBand(float centerA, float centerB, float tolerance) {
        return Math.abs(centerA - centerB) <= tolerance;
    }
}
