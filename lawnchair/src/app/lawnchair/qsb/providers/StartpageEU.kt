package app.lawnchair.qsb.providers

import app.lawnchair.animateToAllApps
import app.lawnchair.qsb.ThemingMethod
import com.android.launcher3.Launcher
import com.android.launcher3.R

data object StartpageEU : QsbSearchProvider(
    id = "startpage-eu",
    name = R.string.search_provider_startpage_eu,
    icon = R.drawable.ic_startpage,
    themingMethod = ThemingMethod.TINT,
    packageName = "",
    website = "https://eu.startpage.com/?segment=startpage.lawnchair",
    type = QsbSearchProviderType.LOCAL,
    sponsored = false,
) {
    override suspend fun launch(launcher: Launcher, forceWebsite: Boolean) {
        // nova-v7: web search is deleted; open the local drawer search instead.
        launcher.animateToAllApps()
        launcher.appsView.searchUiManager.editText?.showKeyboard()
    }
}
