package app.lawnchair.search.algorithms.engine

import android.content.pm.ShortcutInfo
import androidx.annotation.StringRes
import app.lawnchair.search.algorithms.data.ContactInfo
import app.lawnchair.search.algorithms.data.IFileInfo
import app.lawnchair.search.algorithms.data.SettingInfo
import com.android.launcher3.model.data.AppInfo

/**
 * A clean, type-safe, internal representation of any possible search result.
 * This is the "domain model" for the search engine. It has no knowledge of the UI.
 */
sealed interface SearchResult {
    data class App(val data: AppInfo) : SearchResult
    data class Contact(val data: ContactInfo) : SearchResult
    data class File(val data: IFileInfo) : SearchResult
    data class Setting(val data: SettingInfo) : SearchResult
    data class Shortcut(val data: ShortcutInfo) : SearchResult
    data class Calculation(val data: app.lawnchair.search.algorithms.data.Calculation) : SearchResult
    sealed interface Action : SearchResult {
        data class EmptyState(
            @StringRes val titleRes: Int,
            @StringRes val subtitleRes: Int,
        ) : Action
        data object SearchSettings : Action
    }
}
