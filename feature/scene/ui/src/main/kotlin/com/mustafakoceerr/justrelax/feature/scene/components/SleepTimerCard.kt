package com.mustafakoceerr.justrelax.feature.scene.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.mustafakoceerr.justrelax.core.presentation.testing.TestTags
import com.mustafakoceerr.justrelax.core.presentation.util.formatCountdown
import com.mustafakoceerr.justrelax.core.ui.util.formatDurationVerbose
import com.mustafakoceerr.justrelax.feature.scene.SleepTimerLimits
import com.mustafakoceerr.justrelax.feature.scene.ui.R
import com.mustafakoceerr.justrelax.core.ui.R as CoreR

/**
 * The sleep timer in the scene panel. Idle: one tap on a usual length starts it, "Other" asks for
 * minutes. Running: the time left, large, with "+15 min" and cancel. One line says the scene fades
 * out in the last minutes.
 */
@Composable
internal fun SleepTimerCard(
    /** Seconds left, or null when no timer is set; read only by the countdown, which ticks each second. */
    timerRemaining: () -> Long?,
    onStart: (seconds: Long) -> Unit,
    onExtend: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Changes only when the timer starts or stops, not on each tick.
    val currentRemaining by rememberUpdatedState(timerRemaining)
    val isRunning by remember { derivedStateOf { currentRemaining() != null } }

    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth().testTag(TestTags.SCENE_SLEEP_TIMER),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Rounded.Bedtime, contentDescription = null)
                Text(stringResource(CoreR.string.sleep_timer), style = MaterialTheme.typography.titleMedium)
            }
            AnimatedContent(targetState = isRunning, label = "SleepTimerCard") { running ->
                if (running) {
                    Running(timerRemaining, onExtend = onExtend, onCancel = onCancel)
                } else {
                    Setup(onStart = onStart)
                }
            }
            Text(stringResource(R.string.scene_timer_fade_info), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Running(timerRemaining: () -> Long?, onExtend: () -> Unit, onCancel: () -> Unit) {
    val minuteUnit = stringResource(CoreR.string.duration_minute_short)
    val extendSeconds = SleepTimerLimits.EXTEND_MINUTES * 60L
    val extendDescription = stringResource(R.string.scene_timer_add_cd, spokenDuration(extendSeconds))
    val cancelDescription = stringResource(R.string.scene_timer_cancel_cd)
    val outline = cardOutline()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TimeLeft(timerRemaining)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onExtend,
                modifier = Modifier.semantics { contentDescription = extendDescription },
            ) { Text("+${SleepTimerLimits.EXTEND_MINUTES} $minuteUnit") }
            OutlinedButton(
                onClick = onCancel,
                border = BorderStroke(1.dp, outline),
                modifier = Modifier.semantics { contentDescription = cancelDescription },
            ) { Text(stringResource(CoreR.string.action_cancel)) }
        }
    }
}

/** Reads the time left on its own, so the tick each second redraws only this text. */
@Composable
private fun TimeLeft(timerRemaining: () -> Long?) {
    val remaining = timerRemaining() ?: return
    val description = stringResource(R.string.scene_timer_left_cd, spokenDuration(remaining))
    Text(
        text = formatCountdown(remaining),
        style = MaterialTheme.typography.displayMedium,
        maxLines = 1,
        modifier = Modifier.semantics { contentDescription = description },
    )
}

@Composable
private fun Setup(onStart: (seconds: Long) -> Unit) {
    var isOtherOpen by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PRESET_MINUTES.forEach { minutes ->
                val seconds = minutes * 60L
                val description = stringResource(R.string.scene_timer_set_cd, spokenDuration(seconds))
                // An action, so it is read as a button; colored like the unselected "Other" chip beside it.
                AssistChip(
                    onClick = { onStart(seconds) },
                    border = AssistChipDefaults.assistChipBorder(enabled = true, borderColor = cardOutline()),
                    colors = AssistChipDefaults.assistChipColors(labelColor = MaterialTheme.colorScheme.onSurfaceVariant),
                    label = { Text(formatDurationVerbose(seconds)) },
                    modifier = Modifier.semantics { contentDescription = description },
                )
            }
            FilterChip(
                selected = isOtherOpen,
                onClick = { isOtherOpen = !isOtherOpen },
                label = { Text(stringResource(R.string.scene_timer_other)) },
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = isOtherOpen, borderColor = cardOutline()),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
        if (isOtherOpen) OtherMinutes(onStart = onStart)
    }
}

/** A number of minutes from 1 to the longest length; Start stays off until the text is one. */
@Composable
private fun OtherMinutes(onStart: (seconds: Long) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val minutes = text.toIntOrNull()?.takeIf { it in 1..SleepTimerLimits.MAX_MINUTES }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    val start: () -> Unit = { minutes?.let { onStart(it * 60L) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        OutlinedTextField(
            value = text,
            onValueChange = { input -> text = input.filter(Char::isDigit).take(MAX_DIGITS) },
            label = { Text(stringResource(R.string.scene_timer_minutes_label)) },
            supportingText = { Text(stringResource(R.string.scene_timer_minutes_hint)) },
            isError = text.isNotEmpty() && minutes == null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { start() }),
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
        )
        Button(onClick = { start() }, enabled = minutes != null, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.scene_timer_start))
        }
    }
}

/** The default outline is too faint on the card in the dark theme. */
@Composable
private fun cardOutline() = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.5f)

/** The usual lengths in minutes. */
private val PRESET_MINUTES = listOf(15, 30, 45, 60, 90)

private const val MAX_DIGITS = 3
