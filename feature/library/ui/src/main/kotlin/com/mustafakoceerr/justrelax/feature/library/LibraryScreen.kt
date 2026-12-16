package com.mustafakoceerr.justrelax.feature.library

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mustafakoceerr.justrelax.core.media.ImportedAudio
import com.mustafakoceerr.justrelax.core.model.LocalizedSound
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.ui.components.JustRelaxTabScaffold
import com.mustafakoceerr.justrelax.core.ui.components.rememberVolumeOf
import com.mustafakoceerr.justrelax.core.ui.controller.GlobalSnackbarController
import com.mustafakoceerr.justrelax.core.ui.util.UserMessageEffect
import com.mustafakoceerr.justrelax.feature.library.components.AddSoundSheet
import com.mustafakoceerr.justrelax.feature.library.components.LibraryContent
import com.mustafakoceerr.justrelax.feature.library.ui.R
import com.mustafakoceerr.justrelax.feature.mysounds.MySoundsMessage
import com.mustafakoceerr.justrelax.feature.mysounds.MySoundsViewModel
import com.mustafakoceerr.justrelax.feature.mysounds.rememberAudioPicker
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import com.mustafakoceerr.justrelax.feature.mysounds.ui.R as MySoundsR

/**
 * The Sounds tab. Adding a sound starts here: [onOpenFreesound] opens the Freesound search,
 * [onOpenMySounds] the list of what the user added, and a file picked from the phone comes back
 * through [onOpenEditor] to be trimmed and named.
 */
@Composable
fun LibraryRoute(
    onOpenSettings: () -> Unit,
    onOpenMySounds: () -> Unit,
    onOpenFreesound: () -> Unit = {},
    onOpenEditor: (ImportedAudio) -> Unit = {},
    viewModel: LibraryViewModel = koinViewModel(),
    mySoundsViewModel: MySoundsViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val importState by mySoundsViewModel.uiState.collectAsStateWithLifecycle()
    val volumeOf = rememberVolumeOf(viewModel.volumes.collectAsStateWithLifecycle())
    val snackbarController = koinInject<GlobalSnackbarController>()
    val pickFile = rememberAudioPicker(mySoundsViewModel::import)

    UserMessageEffect(uiState.userMessage?.text(), viewModel::onMessageShown) { snackbarController.showSnackbar(it) }
    UserMessageEffect(importState.userMessage?.text(), mySoundsViewModel::onMessageShown) { snackbarController.showSnackbar(it) }
    LaunchedEffect(importState.editorToOpen) {
        importState.editorToOpen?.let {
            mySoundsViewModel.onEditorOpened()
            onOpenEditor(it)
        }
    }

    LibraryScreen(
        uiState = uiState,
        volumeOf = volumeOf,
        isImporting = importState.isImporting,
        onOpenSettings = onOpenSettings,
        onOpenMySounds = onOpenMySounds,
        onOpenFreesound = onOpenFreesound,
        onPickFile = pickFile,
        onSoundClick = viewModel::toggleSound,
        onVolumeChange = viewModel::changeVolume,
        onFrequencyChange = viewModel::changeFrequency,
        onRetry = viewModel::retry,
    )
}

@Composable
fun LibraryScreen(
    uiState: LibraryUiState,
    volumeOf: (soundId: String) -> Float,
    isImporting: Boolean,
    onOpenSettings: () -> Unit,
    onOpenMySounds: () -> Unit,
    onOpenFreesound: () -> Unit,
    onPickFile: () -> Unit,
    onSoundClick: (LocalizedSound) -> Unit,
    onVolumeChange: (soundId: String, volume: Float) -> Unit,
    onFrequencyChange: (soundId: String, frequency: EventFrequency) -> Unit,
    onRetry: () -> Unit,
) {
    var isAddSheetOpen by rememberSaveable { mutableStateOf(false) }

    JustRelaxTabScaffold(
        title = stringResource(R.string.library_title),
        actions = {
            IconButton(onClick = onOpenSettings) {
                Icon(
                    Icons.Outlined.Settings,
                    stringResource(R.string.action_settings)
                )
            }
        }
    ) { innerPadding ->
        LibraryContent(
            uiState = uiState,
            volumeOf = volumeOf,
            isImporting = isImporting,
            onAddSound = { isAddSheetOpen = true },
            onSoundClick = onSoundClick,
            onVolumeChange = onVolumeChange,
            onFrequencyChange = onFrequencyChange,
            onRetry = onRetry,
            modifier = Modifier.padding(innerPadding)
        )
    }

    if (isAddSheetOpen) {
        AddSoundSheet(
            hasOwnSounds = uiState.userSounds.isNotEmpty(),
            onDismiss = { isAddSheetOpen = false },
            onPickFile = onPickFile,
            onOpenFreesound = onOpenFreesound,
            onOpenMySounds = onOpenMySounds,
        )
    }
}

@Composable
private fun LibraryMessage.text(): String = when (this) {
    LibraryMessage.DownloadFailed -> stringResource(R.string.download_failed)
    is LibraryMessage.Text -> value
}

@Composable
private fun MySoundsMessage.text(): String = when (this) {
    MySoundsMessage.ImportFailed -> stringResource(MySoundsR.string.mysounds_import_failed)
}
