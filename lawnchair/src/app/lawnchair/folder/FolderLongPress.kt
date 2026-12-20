package app.lawnchair.folder

import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import app.lawnchair.LawnchairLauncher
import app.lawnchair.preferences2.PreferenceManager2
import app.lawnchair.preferences2.firstCached
import com.android.launcher3.AbstractFloatingView
import com.android.launcher3.DropTarget
import com.android.launcher3.Launcher
import com.android.launcher3.LauncherSettings.Favorites.CONTAINER_DESKTOP
import com.android.launcher3.R
import com.android.launcher3.dragndrop.DragOptions
import com.android.launcher3.folder.FolderIcon
import com.android.launcher3.logging.StatsLogManager
import com.android.launcher3.model.data.ItemInfo
import com.android.launcher3.views.OptionsPopupView

/**
 * Home-screen folders aren't [com.android.launcher3.BubbleTextView]s, so a long-press on one
 * can't use the app icon's `PopupContainerWithArrow` options popup. Left unhandled, a folder's
 * long-press falls straight into a drag/reorder with no way to reach its options -- unlike an
 * app icon, where a plain long-press shows a popup and only turns into a drag once the finger
 * moves past a threshold.
 *
 * This builds a lighter options popup (the same [OptionsPopupView] mechanism already used for
 * app-drawer folders) together with a matching [DragOptions.PreDragCondition], so a folder's
 * long-press behaves the same way: show the popup immediately, only start a real drag once the
 * finger moves far enough.
 */
object FolderLongPress {

    fun startLongPressAction(folderIcon: FolderIcon): DragOptions.PreDragCondition? {
        val folderInfo = folderIcon.mInfo
        // App-drawer folders show their own popup via getAllAppsItemLongClickListener and never
        // reach this path; this guard just keeps that behavior unchanged if that ever changes.
        if (folderInfo.container == ItemInfo.NO_ID) return null

        val launcher = Launcher.getLauncher(folderIcon.context)
        val bounds = Rect()
        launcher.dragLayer.getDescendantRectRelativeToSelf(folderIcon, bounds)
        val items = mutableListOf(
            OptionsPopupView.OptionItem(
                launcher,
                if (FolderCoverMode.isEnabled(folderInfo)) {
                    R.string.disable_cover_mode
                } else {
                    R.string.enable_cover_mode
                },
                R.drawable.ic_apps,
                StatsLogManager.LauncherEvent.IGNORE,
            ) {
                folderIcon.toggleCoverMode()
                true
            },
        )
        // Nova-parity (nova-v11): folders also need a delete entry, since
        // the top delete drop target was removed in nova-v9. Uses the same
        // delete path as icons (undo snackbar included); contained apps
        // are not uninstalled, only the folder and its shortcut rows go.
        if (launcher is LawnchairLauncher) {
            val prefs2 = PreferenceManager2.getInstance(launcher)
            val locked = prefs2.lockHomeScreen.firstCached()
            if (!locked) {
                items += OptionsPopupView.OptionItem(
                    launcher,
                    R.string.remove_drop_target_label,
                    R.drawable.ic_remove_no_shadow,
                    StatsLogManager.LauncherEvent.IGNORE,
                ) {
                    AbstractFloatingView.closeAllOpenViewsExcept(
                        launcher,
                        AbstractFloatingView.TYPE_FOLDER,
                    )
                    val handler = launcher.dropTargetHandler
                    handler.prepareToUndoDelete()
                    handler.onDeleteComplete(folderInfo, folderIcon)
                    true
                }
            }
            if (!locked && prefs2.freePlacement.firstCached() &&
                folderInfo.container == CONTAINER_DESKTOP
            ) {
                items += OptionsPopupView.OptionItem(
                    launcher,
                    R.string.free_align_row,
                    R.drawable.ic_align_row,
                    StatsLogManager.LauncherEvent.IGNORE,
                ) {
                    launcher.workspace.alignFreeItem(folderInfo, folderIcon, true)
                    true
                }
                items += OptionsPopupView.OptionItem(
                    launcher,
                    R.string.free_align_column,
                    R.drawable.ic_align_column,
                    StatsLogManager.LauncherEvent.IGNORE,
                ) {
                    launcher.workspace.alignFreeItem(folderInfo, folderIcon, false)
                    true
                }
                items += OptionsPopupView.OptionItem(
                    launcher,
                    R.string.free_distribute_row,
                    R.drawable.ic_distribute_row,
                    StatsLogManager.LauncherEvent.IGNORE,
                ) {
                    launcher.workspace.distributeFreeBand(folderInfo, folderIcon, true)
                    true
                }
                items += OptionsPopupView.OptionItem(
                    launcher,
                    R.string.free_distribute_column,
                    R.drawable.ic_distribute_column,
                    StatsLogManager.LauncherEvent.IGNORE,
                ) {
                    launcher.workspace.distributeFreeBand(folderInfo, folderIcon, false)
                    true
                }
            }
        }
        val popup = OptionsPopupView.show<Launcher>(
            launcher,
            RectF(bounds),
            items,
            true,
        ) ?: return null

        val threshold = folderIcon.resources.getDimensionPixelSize(R.dimen.deep_shortcuts_start_drag_threshold)
        return object : DragOptions.PreDragCondition {
            override fun shouldStartDrag(distanceDragged: Double) = distanceDragged > threshold

            override fun onPreDragStart(dragObject: DropTarget.DragObject) {
                folderIcon.setIconVisible(false)
            }

            override fun onPreDragEnd(dragObject: DropTarget.DragObject, dragStarted: Boolean) {
                folderIcon.setIconVisible(true)
                if (dragStarted) {
                    popup.close(true)
                } else {
                    folderIcon.visibility = View.VISIBLE
                }
            }
        }
    }
}
