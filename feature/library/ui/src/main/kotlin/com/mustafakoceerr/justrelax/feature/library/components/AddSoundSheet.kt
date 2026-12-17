package com.mustafakoceerr.justrelax.feature.library.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import com.mustafakoceerr.justrelax.feature.library.ui.R

/**
 * The ways to add a sound: a file from the phone, a search on Freesound and, once the user has
 * added some, the list of them. Choosing one closes the sheet first.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddSoundSheet(
    hasOwnSounds: Boolean,
    onDismiss: () -> Unit,
    onPickFile: () -> Unit,
    onOpenFreesound: () -> Unit,
    onOpenMySounds: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.navigationBarsPadding().padding(bottom = 8.dp)) {
            Text(
                text = stringResource(R.string.library_add_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp),
            )
            AddOption(
                icon = Icons.Rounded.FolderOpen,
                title = stringResource(R.string.library_add_file),
                description = stringResource(R.string.library_add_file_description),
                onClick = { onDismiss(); onPickFile() },
            )
            AddOption(
                icon = Icons.Rounded.TravelExplore,
                title = stringResource(R.string.library_add_freesound),
                description = stringResource(R.string.library_add_freesound_description),
                onClick = { onDismiss(); onOpenFreesound() },
            )
            if (hasOwnSounds) {
                AddOption(
                    icon = Icons.Rounded.LibraryMusic,
                    title = stringResource(R.string.action_my_sounds),
                    description = stringResource(R.string.library_add_mine_description),
                    onClick = { onDismiss(); onOpenMySounds() },
                )
            }
        }
    }
}

@Composable
private fun AddOption(icon: ImageVector, title: String, description: String, onClick: () -> Unit) {
    ListItem(
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        leadingContent = { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}
