package com.mustafakoceerr.justrelax.feature.library.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mustafakoceerr.justrelax.core.model.LocalizedSound
import com.mustafakoceerr.justrelax.core.model.SoundCategory
import com.mustafakoceerr.justrelax.core.model.SoundIcon
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.ui.components.CenteredLoading
import com.mustafakoceerr.justrelax.core.ui.components.SoundCardGrid
import com.mustafakoceerr.justrelax.core.ui.components.SoundCardSection
import com.mustafakoceerr.justrelax.core.ui.util.title
import com.mustafakoceerr.justrelax.feature.library.LibraryUiState
import com.mustafakoceerr.justrelax.feature.library.ui.R

/** The user's own sounds first, then the built-in ones under their category, in one scrolling grid. */
@Composable
fun LibraryContent(
    uiState: LibraryUiState,
    volumeOf: (soundId: String) -> Float,
    isImporting: Boolean,
    onAddSound: () -> Unit,
    onSoundClick: (LocalizedSound) -> Unit,
    onVolumeChange: (soundId: String, volume: Float) -> Unit,
    onFrequencyChange: (soundId: String, frequency: EventFrequency) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ownTitle = stringResource(R.string.action_my_sounds)
    val categoryTitles = SoundCategory.entries.map { it.title() }
    val sections = remember(uiState.userSounds, uiState.builtInCategories, ownTitle, categoryTitles) {
        buildList {
            if (uiState.userSounds.isNotEmpty()) {
                add(SoundCardSection(OWN_SECTION, ownTitle, SoundIcon.MUSIC, uiState.userSounds))
            }
            uiState.builtInCategories.forEach { (category, sounds) ->
                add(SoundCardSection(category.id, categoryTitles[category.ordinal], category.defaultIcon, sounds))
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (uiState.isLoading) {
            CenteredLoading()
        } else if (uiState.isEmpty) {
            EmptyLibrary(onRetry = onRetry)
        } else {
            SoundCardGrid(
                sections = sections,
                cards = uiState.sceneCards,
                volumeOf = volumeOf,
                downloadingSoundIds = uiState.downloadingSoundIds,
                onSoundClick = onSoundClick,
                onVolumeChange = onVolumeChange,
                onFrequencyChange = onFrequencyChange,
                // The last row stays clear of the add button.
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                // How the tiles work, in one line: the volume slide is not obvious otherwise.
                header = {
                    Text(
                        text = stringResource(R.string.library_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (!uiState.isLoading) {
            ExtendedFloatingActionButton(
                onClick = { if (!isImporting) onAddSound() },
                icon = {
                    if (isImporting) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                    }
                },
                text = { Text(stringResource(R.string.library_add_sound)) },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            )
        }
    }
}

private const val OWN_SECTION = "own"

@Composable
private fun EmptyLibrary(onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        Text(text = stringResource(R.string.library_empty_title), style = MaterialTheme.typography.titleLarge)
        Text(
            text = stringResource(R.string.library_empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRetry) { Text(stringResource(R.string.action_retry)) }
    }
}
