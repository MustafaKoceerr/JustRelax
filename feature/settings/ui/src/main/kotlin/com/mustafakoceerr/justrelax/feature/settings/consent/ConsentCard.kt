package com.mustafakoceerr.justrelax.feature.settings.consent

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mustafakoceerr.justrelax.core.presentation.testing.TestTags
import com.mustafakoceerr.justrelax.feature.settings.ui.R
import org.koin.compose.viewmodel.koinViewModel

/**
 * Asks once whether usage statistics and crash reports may be sent. Nothing is drawn, and no space
 * is taken, once the user has answered (here or in Settings) or while the answer is still loading.
 */
@Composable
fun ConsentCard(modifier: Modifier = Modifier, viewModel: ConsentViewModel = koinViewModel()) {
    val isAnswered by viewModel.isAnswered.collectAsStateWithLifecycle()
    if (isAnswered != false) return

    ConsentCardContent(
        onAccept = { viewModel.answer(granted = true) },
        onDecline = { viewModel.answer(granted = false) },
        onOpenPrivacyPolicy = viewModel::openPrivacyPolicy,
        modifier = modifier,
    )
}

/** Two answers of equal weight: declining is as easy as agreeing. */
@Composable
fun ConsentCardContent(
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.consent_title), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(R.string.consent_point_sent),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.consent_point_never),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onOpenPrivacyPolicy) { Text(stringResource(R.string.consent_privacy_policy)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(onClick = onDecline, modifier = Modifier.weight(1f).testTag(TestTags.CONSENT_DECLINE)) {
                    Text(stringResource(R.string.consent_decline))
                }
                FilledTonalButton(onClick = onAccept, modifier = Modifier.weight(1f).testTag(TestTags.CONSENT_ACCEPT)) {
                    Text(stringResource(R.string.consent_accept))
                }
            }
        }
    }
}
