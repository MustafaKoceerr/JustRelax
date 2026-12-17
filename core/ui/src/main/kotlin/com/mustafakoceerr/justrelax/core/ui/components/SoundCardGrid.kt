package com.mustafakoceerr.justrelax.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.mustafakoceerr.justrelax.core.model.LocalizedSound
import com.mustafakoceerr.justrelax.core.model.SoundIcon
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.presentation.SceneCards
import com.mustafakoceerr.justrelax.core.presentation.testing.TestTags
import com.mustafakoceerr.justrelax.core.ui.icon.imageVector

/** A titled run of sound cards in [SoundCardGrid]. [key] tells the sections apart. */
@Immutable
data class SoundCardSection(
    val key: String,
    val title: String,
    val icon: SoundIcon,
    val sounds: List<LocalizedSound>,
)

/**
 * The library's sound cards in one scrolling grid: each section has a full-width heading above
 * its cards, and an optional full-width [header] sits above all of them.
 */
@Composable
fun SoundCardGrid(
    sections: List<SoundCardSection>,
    cards: SceneCards,
    volumeOf: (soundId: String) -> Float,
    onSoundClick: (LocalizedSound) -> Unit,
    onVolumeChange: (soundId: String, volume: Float) -> Unit,
    onFrequencyChange: (soundId: String, frequency: EventFrequency) -> Unit,
    modifier: Modifier = Modifier,
    downloadingSoundIds: Set<String> = emptySet(),
    contentPadding: PaddingValues = PaddingValues(16.dp),
    header: (@Composable () -> Unit)? = null,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        modifier = modifier.testTag(TestTags.SOUND_GRID),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (header != null) {
            item(key = HEADER_KEY, span = { GridItemSpan(maxLineSpan) }, contentType = HEADER_KEY) { header() }
        }
        sections.forEach { section ->
            item(key = "section:${section.key}", span = { GridItemSpan(maxLineSpan) }, contentType = SECTION_TITLE) {
                SectionTitle(section)
            }
            soundCardItems(
                sounds = section.sounds,
                cards = cards,
                volumeOf = volumeOf,
                onSoundClick = onSoundClick,
                onVolumeChange = onVolumeChange,
                onFrequencyChange = onFrequencyChange,
                downloadingIds = downloadingSoundIds,
            )
        }
    }
}

@Composable
private fun SectionTitle(section: SoundCardSection) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 2.dp)
            .semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Icon(
                section.icon.imageVector,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(6.dp).size(20.dp),
            )
        }
        Text(
            text = section.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private const val HEADER_KEY = "header"
private const val SECTION_TITLE = "section"
