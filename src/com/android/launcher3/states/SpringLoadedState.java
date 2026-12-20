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

import static com.android.launcher3.logging.StatsLogManager.LAUNCHER_STATE_HOME;

import android.content.Context;

import com.android.launcher3.Launcher;
import com.android.launcher3.LauncherState;
import com.android.launcher3.views.ActivityContext;

/**
 * Definition for spring loaded state used during drag and drop.
 */
public class SpringLoadedState extends LauncherState {

    // Nova-parity: no FLAG_WORKSPACE_HAS_BACKGROUNDS, so pages do not turn into cards
    // while dragging. FLAG_MULTI_PAGE stays so adjacent pages still draw during a
    // page-change snap and the page indicator stays visible.
    private static final int STATE_FLAGS = FLAG_MULTI_PAGE
            | FLAG_WORKSPACE_INACCESSIBLE | FLAG_DISABLE_RESTORE
            | FLAG_WORKSPACE_ICONS_CAN_BE_DRAGGED;

    public SpringLoadedState(int id) {
        super(id, LAUNCHER_STATE_HOME, STATE_FLAGS);
    }

    @Override
    public int getTransitionDuration(ActivityContext context, boolean isToState) {
        return 150;
    }

    /**
     * Nova-parity: dragging must not shrink the workspace. Stock spring-loaded mode scaled
     * the page down (DeviceProfile#getWorkspaceSpringLoadScale) to reveal neighbouring
     * pages and the drop-target bar; here the workspace stays at scale 1.0 with no
     * translation, exactly like NORMAL. The drop-target bar overlays the top of the
     * full-size page, and page changes use edge hover (see Workspace).
     */
    @Override
    public ScaleAndTranslation getWorkspaceScaleAndTranslation(Launcher launcher) {
        return new ScaleAndTranslation(NO_SCALE, NO_OFFSET, NO_OFFSET);
    }

    @Override
    protected float getDepthUnchecked(Context context) {
        // No wallpaper depth zoom while dragging either.
        return 0f;
    }

    @Override
    public ScaleAndTranslation getHotseatScaleAndTranslation(Launcher launcher) {
        return new ScaleAndTranslation(1, 0, 0);
    }

    @Override
    public float getWorkspaceBackgroundAlpha(Launcher launcher) {
        // No dimming scrim behind the (no longer shrunk) page while dragging.
        return 0f;
    }
}
