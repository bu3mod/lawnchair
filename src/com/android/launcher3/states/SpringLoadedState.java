/*
 * Copyright (C) 2017 The Android Open Source Project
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
package com.android.launcher3.states;

import static com.android.launcher3.Flags.enableScalingRevealHomeAnimation;
import static com.android.launcher3.logging.StatsLogManager.LAUNCHER_STATE_HOME;

import android.content.Context;

import com.android.launcher3.DeviceProfile;
import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherState;
import com.android.launcher3.Workspace;
import com.android.launcher3.views.ActivityContext;

import app.lawnchair.preferences2.PreferenceCacheExtensionsKt;
import app.lawnchair.preferences2.PreferenceManager2;

/**
 * Definition for spring loaded state used during drag and drop.
 */
public class SpringLoadedState extends LauncherState {

    // Nova-parity: no FLAG_WORKSPACE_HAS_BACKGROUNDS (the page-card background is
    // applied conditionally in WorkspaceStateTransitionAnimation instead, since
    // state flags are static). FLAG_MULTI_PAGE stays so adjacent pages still draw
    // during a page-change snap and the page indicator stays visible.
    private static final int STATE_FLAGS = FLAG_MULTI_PAGE
            | FLAG_WORKSPACE_INACCESSIBLE | FLAG_DISABLE_RESTORE
            | FLAG_WORKSPACE_ICONS_CAN_BE_DRAGGED;

    public static final float DEPTH_15_PERCENT = 0.15f;

    /**
     * Nova-parity (nova-v14): the stock spring-loaded workspace shrink (page card,
     * scrim, wallpaper depth) is enabled only while free placement is OFF, i.e. in
     * grid/subgrid mode, where dragging at full size made items hard to move. With
     * free placement ON the workspace stays full-size while dragging (nova-v6
     * behaviour). Read at drag/state-transition time, so toggling the preference
     * mid-drag does not change the current drag.
     */
    public static boolean isShrinkEnabled(Context context) {
        return !PreferenceCacheExtensionsKt.firstCached(
                PreferenceManager2.getInstance(context).getFreePlacement());
    }

    public SpringLoadedState(int id) {
        super(id, LAUNCHER_STATE_HOME, STATE_FLAGS);
    }

    @Override
    public int getTransitionDuration(ActivityContext context, boolean isToState) {
        return 150;
    }

    @Override
    public ScaleAndTranslation getWorkspaceScaleAndTranslation(Launcher launcher) {
        if (!isShrinkEnabled(launcher)) {
            // Free placement: no shrink, exactly like NORMAL (nova-v6).
            return new ScaleAndTranslation(NO_SCALE, NO_OFFSET, NO_OFFSET);
        }
        // Grid/subgrid mode: stock spring-loaded shrink, revealing neighbouring
        // pages. The top drop-target bar stays deleted (nova-v9); its reserved
        // band simply stays empty above the shrunk page.
        DeviceProfile grid = launcher.getDeviceProfile();
        Workspace<?> ws = launcher.getWorkspace();
        if (ws.getChildCount() == 0) {
            return super.getWorkspaceScaleAndTranslation(launcher);
        }

        float shrunkTop = grid.getCellLayoutSpringLoadShrunkTop();
        float scale = grid.getWorkspaceSpringLoadScale(launcher);

        float halfHeight = ws.getHeight() / 2;
        float myCenter = ws.getTop() + halfHeight;
        float cellTopFromCenter = halfHeight - ws.getChildAt(0).getTop();
        float actualCellTop = myCenter - cellTopFromCenter * scale;
        return new ScaleAndTranslation(scale, 0, shrunkTop - actualCellTop);
    }

    @Override
    protected float getDepthUnchecked(Context context) {
        if (!isShrinkEnabled(context)) {
            return 0f;
        }
        if (enableScalingRevealHomeAnimation()) {
            return DEPTH_15_PERCENT;
        } else {
            return 0.5f;
        }
    }

    @Override
    public ScaleAndTranslation getHotseatScaleAndTranslation(Launcher launcher) {
        return new ScaleAndTranslation(1, 0, 0);
    }

    @Override
    public float getWorkspaceBackgroundAlpha(Launcher launcher) {
        // Dimming scrim behind the shrunk page, grid/subgrid mode only.
        return isShrinkEnabled(launcher) ? 0.2f : 0f;
    }
}
