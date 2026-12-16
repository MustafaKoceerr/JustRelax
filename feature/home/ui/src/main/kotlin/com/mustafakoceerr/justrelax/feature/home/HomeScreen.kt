package com.mustafakoceerr.justrelax.feature.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.ui.components.JustRelaxTabScaffold
import com.mustafakoceerr.justrelax.core.ui.controller.GlobalSnackbarController
import com.mustafakoceerr.justrelax.core.ui.util.UserMessageEffect
import com.mustafakoceerr.justrelax.core.ui.util.presetSceneName
import com.mustafakoceerr.justrelax.feature.home.components.CardMenu
import com.mustafakoceerr.justrelax.feature.home.components.CardState
import com.mustafakoceerr.justrelax.feature.home.components.SceneCard
import com.mustafakoceerr.justrelax.feature.home.cover.presetCover
import com.mustafakoceerr.justrelax.feature.home.cover.savedCover
import com.mustafakoceerr.justrelax.feature.home.ui.R
import com.mustafakoceerr.justrelax.feature.saved.SavedMessage
import com.mustafakoceerr.justrelax.feature.saved.SavedMixItem
import com.mustafakoceerr.justrelax.feature.saved.SavedUiState
import com.mustafakoceerr.justrelax.feature.saved.SavedViewModel
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

/**
 * The Scenes tab, the app's first screen: a greeting, the user's saved scenes (if any), then the
 * ready-made scenes by mood. [footer] is drawn below everything.
 */
@Composable
fun HomeRoute(onOpenSettings: () -> Unit, footer: @Composable () -> Unit = {}) {
    val viewModel = koinViewModel<HomeViewModel>()
    val savedViewModel = koinViewModel<SavedViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedState by savedViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarController = koinInject<GlobalSnackbarController>()

    // The hour is read when the screen comes into view, never while it is on screen.
    LifecycleStartEffect(viewModel) {
        viewModel.refreshTime()
        onStopOrDispose { }
    }

    val playFailed = stringResource(R.string.home_play_failed)
    UserMessageEffect(uiState.message?.let { playFailed }, viewModel::onMessageShown) { snackbarController.showSnackbar(it) }
    SavedMessageEffect(savedState, savedViewModel, snackbarController)

    HomeScreen(
        uiState = uiState,
        saved = savedState.mixes,
        onOpenSettings = onOpenSettings,
        onPresetClick = viewModel::onPresetClick,
        // Paused or playing in the player: pause or resume it; otherwise play it as it was saved.
        onSavedClick = { id -> viewModel.onSavedClick(id) { savedViewModel.playMix(id) } },
        onSavedDelete = savedViewModel::deleteMix,
        footer = footer,
    )
}

/** A deleted scene offers "undo" as the snackbar's action. */
@Composable
private fun SavedMessageEffect(state: SavedUiState, viewModel: SavedViewModel, snackbarController: GlobalSnackbarController) {
    val message = state.message
    val text = when (message) {
        is SavedMessage.Deleted -> stringResource(R.string.home_scene_deleted, message.name)
        SavedMessage.PlayFailed -> stringResource(R.string.home_play_failed)
        null -> null
    }
    val undo = stringResource(R.string.home_action_undo)
    LaunchedEffect(message) {
        if (message == null || text == null) return@LaunchedEffect
        val result = snackbarController.showSnackbar(
            message = text,
            actionLabel = undo.takeIf { message is SavedMessage.Deleted },
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
        viewModel.onMessageShown()
    }
}

@Composable
internal fun HomeScreen(
    uiState: HomeUiState,
    saved: List<SavedMixItem>,
    onOpenSettings: () -> Unit,
    onPresetClick: (id: String) -> Unit,
    onSavedClick: (id: Long) -> Unit,
    onSavedDelete: (id: Long) -> Unit,
    footer: @Composable () -> Unit = {},
) {
    val gridState = rememberLazyGridState()
    // Saved scenes load (or come back from an undo) after the presets are shown. The grid keeps
    // the item it showed first in place, which would hide them above the top; at the top, stay there.
    val savedCount = remember { intArrayOf(saved.size) }
    SideEffect {
        if (saved.size > savedCount[0] && gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0) {
            gridState.requestScrollToItem(0)
        }
        savedCount[0] = saved.size
    }
    JustRelaxTabScaffold(
        title = uiState.greeting.text(),
        actions = {
            IconButton(onClick = onOpenSettings, modifier = Modifier.testTag(HomeTestTags.SETTINGS)) {
                Icon(Icons.Outlined.Settings, contentDescription = stringResource(R.string.home_action_settings))
            }
        },
    ) { innerPadding ->
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = CARD_MIN_WIDTH),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(innerPadding)
                .testTag(HomeTestTags.GRID),
        ) {
            if (saved.isNotEmpty()) {
                header("saved") { stringResource(R.string.home_section_yours) }
                items(saved, key = { "saved_${it.id}" }) { mix ->
                    SavedCard(
                        mix = mix,
                        state = uiState.currentSaved?.takeIf { it.id == mix.id }.let { current ->
                            when {
                                current == null -> CardState.IDLE
                                current.isPlaying -> CardState.PLAYING
                                else -> CardState.PAUSED
                            }
                        },
                        onClick = onSavedClick,
                        onDelete = onSavedDelete,
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            uiState.groups.forEach { group ->
                header(group.mood.name) { group.mood.title() }
                items(group.presets, key = { it.id }) { preset ->
                    val current = uiState.current
                    val state = when {
                        uiState.preparingId == preset.id -> CardState.PREPARING
                        current?.id == preset.id -> if (current.isPlaying) CardState.PLAYING else CardState.PAUSED
                        else -> CardState.IDLE
                    }
                    SceneCard(
                        name = presetSceneName(preset.id),
                        cover = remember(preset.id) { presetCover(preset.id) },
                        state = state,
                        onClick = { onPresetClick(preset.id) },
                        modifier = Modifier
                            .animateItem()
                            .testTag(HomeTestTags.preset(preset.id)),
                    )
                }
            }
            item(key = "footer", span = { GridItemSpan(maxLineSpan) }, contentType = "footer") { footer() }
        }
    }
}

@Composable
private fun SavedCard(
    mix: SavedMixItem,
    state: CardState,
    onClick: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    SceneCard(
        name = mix.title,
        // Keyed by name (unique per user), so an undone delete brings back the same cover.
        cover = remember(mix.title) { savedCover(mix.title.lowercase().hashCode().toLong()) },
        state = state,
        onClick = { onClick(mix.id) },
        menu = remember(mix.id, onDelete) { CardMenu { onDelete(mix.id) } },
        modifier = modifier.testTag(HomeTestTags.saved(mix.id)),
    )
}

private fun LazyGridScope.header(key: String, title: @Composable () -> String) {
    item(key = "header_$key", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
        Text(
            text = title(),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
                .animateItem()
                .padding(top = 12.dp, bottom = 2.dp)
                .semantics { heading() },
        )
    }
}

@Composable
private fun Greeting.text(): String = stringResource(
    when (this) {
        Greeting.MORNING -> R.string.home_greeting_morning
        Greeting.AFTERNOON -> R.string.home_greeting_afternoon
        Greeting.EVENING -> R.string.home_greeting_evening
        Greeting.NIGHT -> R.string.home_greeting_night
    },
)

@Composable
private fun SceneMood.title(): String = stringResource(
    when (this) {
        SceneMood.SLEEP -> R.string.home_mood_sleep
        SceneMood.FOCUS -> R.string.home_mood_focus
        SceneMood.UNWIND -> R.string.home_mood_unwind
    },
)

private val CARD_MIN_WIDTH = 148.dp
