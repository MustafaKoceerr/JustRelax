package com.mustafakoceerr.justrelax.feature.library

import com.mustafakoceerr.justrelax.core.presentation.SceneCards
import com.mustafakoceerr.justrelax.core.model.SoundCategory
import com.mustafakoceerr.justrelax.core.model.LocalizedSound

data class LibraryUiState(
    val isLoading: Boolean = true,
    val categories: Map<SoundCategory, List<LocalizedSound>> = emptyMap(),
    val selectedCategory: SoundCategory? = null,
    /** What the user added (own files, Freesound), newest last as the repository lists them. */
    val userSounds: List<LocalizedSound> = emptyList(),
    /** The built-in sounds by category, in the order of [SoundCategory]; one list for the whole screen. */
    val builtInCategories: Map<SoundCategory, List<LocalizedSound>> = emptyMap(),
    /** Which sounds play and how often, for the sound cards. Volumes are in [LibraryViewModel.volumes]. */
    val sceneCards: SceneCards = SceneCards(),
    val downloadingSoundIds: Set<String> = emptySet(),
    val userMessage: LibraryMessage? = null,
) {
    /** Nothing in the library yet, e.g. a first launch without internet. */
    val isEmpty: Boolean get() = !isLoading && categories.isEmpty()
}
