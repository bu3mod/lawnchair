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
package com.android.launcher3.model;

import static com.android.launcher3.WorkspaceLayoutManager.FIRST_SCREEN_ID;

import android.content.Context;
import android.util.LongSparseArray;

import app.lawnchair.preferences2.PreferenceManager2;
import com.android.launcher3.BuildConfig;
import com.android.launcher3.BuildConfigs;
import com.android.launcher3.InvariantDeviceProfile;
import com.android.launcher3.LauncherModel;
import com.android.launcher3.LauncherSettings;
import com.android.launcher3.model.data.ItemInfo;
import com.android.launcher3.util.FreePlacementMath;
import com.android.launcher3.util.GridOccupancy;
import com.android.launcher3.util.IntArray;
import com.android.launcher3.util.IntSet;

import app.lawnchair.preferences2.PreferenceCacheExtensionsKt;
import app.lawnchair.preferences2.PreferenceManager2;
import java.util.ArrayList;

import javax.inject.Inject;

/**
 * Utility class to help find space for new workspace items
 */
public class WorkspaceItemSpaceFinder {

    private BgDataModel mDataModel;
    private InvariantDeviceProfile mIDP;
    private LauncherModel mModel;

    @Inject
    public WorkspaceItemSpaceFinder(
            BgDataModel dataModel, InvariantDeviceProfile idp, LauncherModel model) {
        mDataModel = dataModel;
        mIDP = idp;
        mModel = model;
    }

    /**
     * Find a position on the screen for the given size or adds a new screen.
     *
     * @return screenId and the coordinates for the item in an int array of size 3.
     */
    public int[] findSpaceForItem(IntArray workspaceScreens, IntArray addedWorkspaceScreensFinal,
            ArrayList<ItemInfo> addItemsFinal, int spanX, int spanY, Context context) {
        return findSpaceForItem(workspaceScreens, addedWorkspaceScreensFinal, addItemsFinal,
                spanX, spanY, context, null);
    }

    /**
     * Like {@link #findSpaceForItem} but, in gridless free mode, also writes
     * the normalized free position to {@code outNorm} (float[2]) and returns
     * approximate cell coords. outNorm stays {-1,-1} in grid mode.
     */
    public int[] findSpaceForItem(IntArray workspaceScreens, IntArray addedWorkspaceScreensFinal,
            ArrayList<ItemInfo> addItemsFinal, int spanX, int spanY, Context context,
            float[] outNorm) {
        if (outNorm != null) {
            outNorm[0] = -1f;
            outNorm[1] = -1f;
        }
        LongSparseArray<ArrayList<ItemInfo>> screenItems = new LongSparseArray<>();

        // Use sBgItemsIdMap as all the items are already loaded.
        synchronized (mDataModel) {
            for (ItemInfo info : mDataModel.itemsIdMap) {
                if (info.container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                    ArrayList<ItemInfo> items = screenItems.get(info.screenId);
                    if (items == null) {
                        items = new ArrayList<>();
                        screenItems.put(info.screenId, items);
                    }
                    items.add(info);
                }
            }
        }

        // Add items that are due to be added to the database from AddWorkspaceItemsTask#execute.
        for (ItemInfo info : addItemsFinal) {
            if (info.container == LauncherSettings.Favorites.CONTAINER_DESKTOP) {
                ArrayList<ItemInfo> items = screenItems.get(info.screenId);
                if (items == null) {
                    items = new ArrayList<>();
                    screenItems.put(info.screenId, items);
                }
                items.add(info);
            }
        }

        // Find appropriate space for the item.
        int screenId = 0;
        int[] coordinates = new int[2];
        boolean found = false;

        int screenCount = workspaceScreens.size();
        // First check the preferred screen.
        IntSet screensToExclude = new IntSet();
        
        PreferenceManager2 prefs = PreferenceManager2.INSTANCE.get(context);
        boolean smartspaceEnabled = PreferenceCacheExtensionsKt.firstCached(prefs.getEnableSmartspace());
        if (smartspaceEnabled) {
            screensToExclude.add(FIRST_SCREEN_ID);
        }

        boolean freeMode = outNorm != null
                && PreferenceCacheExtensionsKt.firstCached(prefs.getFreePlacement());
        for (int screen = 0; screen < screenCount; screen++) {
            screenId = workspaceScreens.get(screen);
            if (screensToExclude.contains(screenId)) {
                continue;
            }
            if (freeMode) {
                float[] pos = findFreeNormInScreen(screenItems.get(screenId), spanX, spanY);
                if (pos != null) {
                    outNorm[0] = pos[0];
                    outNorm[1] = pos[1];
                    coordinates[0] = FreePlacementMath.approxCell(pos[0], mIDP.numColumns);
                    coordinates[1] = FreePlacementMath.approxCell(pos[1], mIDP.numRows);
                    found = true;
                    break;
                }
            } else if (findNextAvailableIconSpaceInScreen(
                    screenItems.get(screenId), coordinates, spanX, spanY)) {
                // We found a space for it
                found = true;
                break;
            }
        }

        if (!found) {
            // Still no position found. Add a new screen to the end.
            screenId = mModel.getModelDbController().getNewScreenId();

            // Save the screen id for binding in the workspace
            workspaceScreens.add(screenId);
            addedWorkspaceScreensFinal.add(screenId);

            if (freeMode) {
                outNorm[0] = 0f;
                outNorm[1] = 0f;
                coordinates[0] = 0;
                coordinates[1] = 0;
            } else if (!findNextAvailableIconSpaceInScreen(
                    screenItems.get(screenId), coordinates, spanX, spanY)) {
                throw new RuntimeException("Can't find space to add the item");
            }
        }
        return new int[]{screenId, coordinates[0], coordinates[1]};
    }

    /** First visually free normalized position on a screen, or null. */
    private float[] findFreeNormInScreen(ArrayList<ItemInfo> items, int spanX, int spanY) {
        int n = items == null ? 0 : items.size();
        float[][] rects = new float[n][4];
        for (int i = 0; i < n; i++) {
            ItemInfo r = items.get(i);
            rects[i][0] = r.effectiveNormX(mIDP.numColumns);
            rects[i][1] = r.effectiveNormY(mIDP.numRows);
            rects[i][2] = FreePlacementMath.spanNorm(r.spanX, mIDP.numColumns);
            rects[i][3] = FreePlacementMath.spanNorm(r.spanY, mIDP.numRows);
        }
        return FreePlacementMath.findFirstFreeNormPosition(
                FreePlacementMath.spanNorm(spanX, mIDP.numColumns),
                FreePlacementMath.spanNorm(spanY, mIDP.numRows), rects);
    }

    private boolean findNextAvailableIconSpaceInScreen(
            ArrayList<ItemInfo> occupiedPos, int[] xy, int spanX, int spanY) {
        GridOccupancy occupied = new GridOccupancy(mIDP.numColumns, mIDP.numRows);
        if (occupiedPos != null) {
            for (ItemInfo r : occupiedPos) {
                occupied.markCells(r, true);
            }
        }
        return occupied.findVacantCell(xy, spanX, spanY);
    }
}
