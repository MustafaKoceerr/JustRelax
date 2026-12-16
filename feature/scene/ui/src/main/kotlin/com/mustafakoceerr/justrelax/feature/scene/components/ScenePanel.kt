package com.mustafakoceerr.justrelax.feature.scene.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.mustafakoceerr.justrelax.core.presentation.util.formatCountdown
import com.mustafakoceerr.justrelax.core.ui.util.presetSceneName
import kotlinx.coroutines.launch
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.SoundKind
import com.mustafakoceerr.justrelax.core.ui.components.EmptyHint
import com.mustafakoceerr.justrelax.core.ui.components.LayerKindLabel
import com.mustafakoceerr.justrelax.core.ui.components.LayerVolumeSlider
import com.mustafakoceerr.justrelax.core.ui.components.SoundLayerRow
import com.mustafakoceerr.justrelax.feature.scene.SceneLayerItem
import com.mustafakoceerr.justrelax.feature.scene.SceneUiState
import com.mustafakoceerr.justrelax.feature.scene.ui.R
import androidx.compose.ui.res.stringResource
import com.mustafakoceerr.justrelax.core.ui.R as CoreR

/**
 * The scene that is playing: its name and play/pause, every sound with its own controls (volume for
 * all, how often for events), the sleep timer, then save and stop all. Shown in a bottom sheet on
 * phones and beside the sounds on wide windows.
 */
@Composable
fun ScenePanel(
    state: SceneUiState,
    volumeOf: (soundId: String) -> Float,
    onPlayPause: () -> Unit,
    onStopAll: () -> Unit,
    /** [suggestedName] is the scene's own name when it has one, to start the name field with. */
    onSave: (suggestedName: String?) -> Unit,
    /** Not used any more; the timer lives in the panel. Kept so callers compile until they drop it. */
    onOpenTimer: () -> Unit = {},
    /** Seconds left on the sleep timer, or null; read only by the timer card's countdown. */
    timerRemaining: () -> Long?,
    onStartTimer: (seconds: Long) -> Unit,
    onCancelTimer: () -> Unit,
    onVolumeChange: (soundId: String, volume: Float) -> Unit,
    onFrequencyChange: (soundId: String, frequency: EventFrequency) -> Unit,
    onRemove: (soundId: String) -> Unit,
    modifier: Modifier = Modifier,
    onExtendTimer: () -> Unit = {},
    /** True to scroll to the timer, such as when the mini player's Sleep button opened the panel. */
    scrollToTimer: Boolean = false,
    /** Called once the panel has scrolled to the timer, so the caller can reset [scrollToTimer]. */
    onTimerShown: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val timerIndex = state.layers.size
    val showTimer = { scope.launch { listState.animateScrollToItem(timerIndex) }; Unit }
    LaunchedEffect(scrollToTimer, state.isVisible) {
        if (scrollToTimer && state.isVisible) {
            listState.animateScrollToItem(state.layers.size)
            onTimerShown()
        }
    }
    // A ready-made scene's name starts the save field; a saved scene's own name is taken already.
    val suggestedName = if (state.savedName == null) state.presetId?.let { presetSceneName(it) } else null
    val title = sceneName(state.presetId, state.savedName, fallback = stringResource(R.string.scene_panel_title))

    Column(modifier = modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.isVisible) SleepButton(timerRemaining = timerRemaining, onClick = showTimer)
            FilledIconButton(onClick = onPlayPause, enabled = state.isVisible) {
                if (state.isPlaying) {
                    Icon(Icons.Rounded.Pause, contentDescription = stringResource(CoreR.string.action_pause))
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(CoreR.string.action_play))
                }
            }
        }

        if (state.layers.isEmpty()) {
            EmptyHint(stringResource(R.string.scene_panel_empty))
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.imePadding(),
            ) {
                items(state.layers, key = { it.soundId }) { layer ->
                    LayerControls(
                        layer = layer,
                        isPlaying = state.isPlaying,
                        volume = { volumeOf(layer.soundId) },
                        onVolumeChange = { onVolumeChange(layer.soundId, it) },
                        onFrequencyChange = { onFrequencyChange(layer.soundId, it) },
                        onRemove = { onRemove(layer.soundId) },
                    )
                }
                item(key = "sleep_timer") {
                    SleepTimerCard(
                        timerRemaining = timerRemaining,
                        onStart = onStartTimer,
                        onExtend = onExtendTimer,
                        onCancel = onCancelTimer,
                    )
                }
                item(key = "actions") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { onSave(suggestedName) }) {
                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_save_scene))
                        }
                        TextButton(onClick = onStopAll) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.action_stop_all))
                        }
                    }
                }
            }
        }
    }
}

/** "Sleep" while the timer is off, the time left while it runs; takes the panel to the timer. */
@Composable
private fun SleepButton(timerRemaining: () -> Long?, onClick: () -> Unit) {
    val description = stringResource(CoreR.string.sleep_timer)
    FilledTonalButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        SleepButtonText(timerRemaining)
    }
}

/** Reads the time left on its own, so the tick each second redraws only this text. */
@Composable
private fun SleepButtonText(timerRemaining: () -> Long?) {
    val remaining = timerRemaining()
    Text(
        text = if (remaining != null) formatCountdown(remaining) else stringResource(R.string.scene_timer_chip),
        maxLines = 1,
    )
}

/** A layer of the scene with its volume, frequency for events, and a remove button. */
@Composable
private fun LayerControls(
    layer: SceneLayerItem,
    isPlaying: Boolean,
    /** Read only by the slider, so dragging it does not recompose the row. */
    volume: () -> Float,
    onVolumeChange: (Float) -> Unit,
    onFrequencyChange: (EventFrequency) -> Unit,
    onRemove: () -> Unit,
) {
    SoundLayerRow(
        icon = layer.icon,
        name = layer.name,
        isPlaying = isPlaying,
        supporting = {
            LayerKindLabel(
                kind = if (layer.frequency == null) SoundKind.BED else SoundKind.EVENT,
                frequency = layer.frequency,
                onFrequencyChange = onFrequencyChange,
            )
        },
        trailing = {
            IconButton(onClick = onRemove) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(CoreR.string.action_remove))
            }
        },
        bottom = { LayerVolumeSlider(volume = volume, onVolumeChange = onVolumeChange, enabled = true) },
    )
}
