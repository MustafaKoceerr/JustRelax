package com.mustafakoceerr.justrelax.feature.scene

import com.mustafakoceerr.justrelax.core.model.SoundIcon
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency

data class SceneUiState(
    val layers: List<SceneLayerItem> = emptyList(),
    val isPlaying: Boolean = false,
    val isSaveDialogVisible: Boolean = false,
    /** What the save dialog's name field starts with, such as an AI mix's name. */
    val saveDialogName: String = "",
    val isSaving: Boolean = false,
    val userMessage: SceneMessage? = null,
    /** The ready-made scene the playing mix is; its name is the string `preset_<id>`. */
    val presetId: String? = null,
    /** The name of the saved scene the playing mix is. At most one of this and [presetId] is set. */
    val savedName: String? = null,
) {
    val isVisible: Boolean get() = layers.isNotEmpty()
}

/**
 * One sound of the scene; [frequency] is null for a bed, which simply loops. Its volume is in
 * [SceneViewModel.volumes].
 */
data class SceneLayerItem(
    val soundId: String,
    val name: String,
    val icon: SoundIcon,
    val frequency: EventFrequency?,
)

/** What the mini player shows. Volumes are left out, so dragging a slider does not redraw it. */
data class MiniPlayerUiState(
    val icons: List<SoundIcon> = emptyList(),
    /** In the app's language, in the scene's order. */
    val names: List<String> = emptyList(),
    val isPlaying: Boolean = false,
    /** Like [SceneUiState.presetId]. Changing a volume or frequency keeps it; adding or removing a sound drops it. */
    val presetId: String? = null,
    val savedName: String? = null,
) {
    val isVisible: Boolean get() = icons.isNotEmpty()
}

/** The sleep timer's limits, shared by the buttons and the field. */
object SleepTimerLimits {
    const val MAX_MINUTES = 720
    const val EXTEND_MINUTES = 15
}
