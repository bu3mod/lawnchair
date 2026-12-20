package app.lawnchair.hotseat

import android.content.Context
import androidx.annotation.LayoutRes
import androidx.annotation.StringRes
import com.android.launcher3.R

sealed class HotseatMode(
    @StringRes val nameResourceId: Int,
    @LayoutRes val layoutResourceId: Int,
) {
    companion object {
        // nova-v7: the bottom (hotseat QSB) search bar is deleted. Every stored
        // value, including "lawnchair" and "google_search" from older versions,
        // resolves to DisabledHotseat so the bar can never render again.
        fun fromString(value: String): HotseatMode = DisabledHotseat

        fun values() = listOf(DisabledHotseat)
    }

    abstract fun isAvailable(context: Context): Boolean
}

object DisabledHotseat : HotseatMode(
    nameResourceId = R.string.hotseat_mode_disabled,
    layoutResourceId = R.layout.empty_view,
) {
    override fun toString(): String = "disabled"

    override fun isAvailable(context: Context): Boolean = true
}
