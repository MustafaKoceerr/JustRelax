package com.mustafakoceerr.justrelax.tabs

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.mustafakoceerr.justrelax.R
import com.mustafakoceerr.justrelax.core.media.ImportedAudio
import com.mustafakoceerr.justrelax.feature.ai.AiRoute
import com.mustafakoceerr.justrelax.feature.home.HomeRoute
import com.mustafakoceerr.justrelax.feature.library.LibraryRoute
import com.mustafakoceerr.justrelax.feature.settings.consent.ConsentCard
import com.mustafakoceerr.justrelax.navigation.MainTab

val MainTab.icon: ImageVector
    get() = when (this) {
        MainTab.HOME -> Icons.Rounded.Landscape
        MainTab.LIBRARY -> Icons.Rounded.GraphicEq
        MainTab.AI -> Icons.Rounded.AutoAwesome
    }

@get:StringRes
private val MainTab.titleRes: Int
    get() = when (this) {
        MainTab.HOME -> R.string.tab_scenes
        MainTab.LIBRARY -> R.string.tab_sounds
        MainTab.AI -> R.string.tab_ai
    }

@Composable
fun MainTab.title(): String = stringResource(titleRes)

/** Content of a bottom-bar tab. Navigation leaving the tab is passed in as callbacks. */
@Composable
fun MainTabContent(
    tab: MainTab,
    onOpenSettings: () -> Unit,
    onOpenMySounds: () -> Unit,
    onOpenFreesound: () -> Unit,
    onSaveScene: (suggestedName: String?) -> Unit,
    onOpenSoundEditor: (ImportedAudio) -> Unit,
) {
    when (tab) {
        MainTab.HOME -> HomeRoute(onOpenSettings = onOpenSettings, footer = { ConsentCard() })
        MainTab.LIBRARY -> LibraryRoute(
            onOpenSettings = onOpenSettings,
            onOpenMySounds = onOpenMySounds,
            onOpenFreesound = onOpenFreesound,
            onOpenEditor = onOpenSoundEditor,
        )
        MainTab.AI -> AiRoute(onSaveScene = onSaveScene)
    }
}
