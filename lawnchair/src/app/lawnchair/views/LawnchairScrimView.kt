package app.lawnchair.views

import android.content.Context
import android.util.AttributeSet
import com.android.launcher3.util.SystemUiController
import com.android.launcher3.views.ScrimView

class LawnchairScrimView(context: Context, attrs: AttributeSet?) : ScrimView(context, attrs) {

    // Nova-parity v9: drawer scrim is opaque white, so status-bar icons must be dark.
    override fun updateSysUiColors() {
        val forceChange = visibility == VISIBLE &&
            alpha > STATUS_BAR_COLOR_FORCE_UPDATE_THRESHOLD
        with(systemUiController) {
            if (forceChange) {
                updateUiState(SystemUiController.UI_STATE_SCRIM_VIEW, !isScrimDark)
            } else {
                updateUiState(SystemUiController.UI_STATE_SCRIM_VIEW, 0)
            }
        }
    }

    override fun isScrimDark() = false
}
