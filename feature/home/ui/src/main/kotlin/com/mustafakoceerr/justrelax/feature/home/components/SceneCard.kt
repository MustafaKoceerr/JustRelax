package com.mustafakoceerr.justrelax.feature.home.components

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mustafakoceerr.justrelax.feature.home.HomeTestTags
import com.mustafakoceerr.justrelax.feature.home.cover.Cover
import com.mustafakoceerr.justrelax.feature.home.cover.coverArt
import com.mustafakoceerr.justrelax.feature.home.ui.R
import kotlin.math.roundToInt

/** Where a card's scene stands with the player. */
internal enum class CardState { IDLE, PREPARING, PLAYING, PAUSED }

/** The name and its state line are drawn in this colour over a scrim made of the cover's [Cover.shade]. */
internal val NameColor = Color(0xFFFFF6EC)

/** The scrim's opacity under the text; with it the name reads at 4.5:1 or better over any cover. */
internal const val NameScrimAlpha = 0.84f

/** A delete entry in the card's menu, for a saved scene. */
@Immutable
internal class CardMenu(val onDelete: () -> Unit)

/**
 * A scene: its drawn cover with the name at the bottom. Tapping plays, pauses or resumes it. The
 * card in the player is outlined and says whether it plays; only a playing card moves.
 */
@Composable
internal fun SceneCard(
    name: String,
    cover: Cover,
    state: CardState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    menu: CardMenu? = null,
) {
    val shape = MaterialTheme.shapes.large
    val isCurrent = state == CardState.PLAYING || state == CardState.PAUSED
    val outline by animateColorAsState(
        targetValue = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
        animationSpec = tween(250),
        label = "SceneCardOutline",
    )
    val stateText = when (state) {
        CardState.IDLE -> null
        CardState.PREPARING -> stringResource(R.string.home_state_preparing)
        CardState.PLAYING -> stringResource(R.string.home_state_playing)
        CardState.PAUSED -> stringResource(R.string.home_state_paused)
    }
    val actionLabel = stringResource(
        when (state) {
            CardState.PLAYING -> R.string.home_action_pause
            CardState.PAUSED -> R.string.home_action_resume
            else -> R.string.home_action_play
        },
    )
    val deleteLabel = stringResource(R.string.home_action_delete)

    Box(
        modifier = modifier
            .minHeightForWidth(COVER_ASPECT)
            .clip(shape)
            .border(if (isCurrent) 2.dp else 1.dp, outline, shape)
            .semantics(mergeDescendants = true) {
                stateText?.let { stateDescription = it }
                if (menu != null) {
                    customActions = listOf(CustomAccessibilityAction(deleteLabel) { menu.onDelete(); true })
                }
            }
            .clickable(onClickLabel = actionLabel, role = Role.Button, onClick = onClick),
    ) {
        // Its own layer: the cover is recorded once and the playing mark never redraws it.
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer()
                .coverArt(cover),
        )
        NameBlock(
            name = name,
            stateText = stateText,
            state = state,
            shade = cover.shade,
            modifier = Modifier.align(Alignment.BottomStart),
        )
        if (menu != null) {
            CardMenuButton(name = name, menu = menu, modifier = Modifier.align(Alignment.TopEnd))
        }
    }
}

@Composable
private fun NameBlock(name: String, stateText: String?, state: CardState, shade: Color, modifier: Modifier = Modifier) {
    val fade = with(LocalDensity.current) { NAME_FADE.toPx() }
    val scrim = remember(shade, fade) {
        Brush.verticalGradient(listOf(shade.copy(alpha = 0f), shade.copy(alpha = NameScrimAlpha)), startY = 0f, endY = fade)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(scrim)
            .padding(start = 14.dp, end = 14.dp, top = NAME_FADE, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = NameColor,
        )
        if (stateText != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                // The card already announces its state.
                modifier = Modifier.clearAndSetSemantics { },
            ) {
                if (state == CardState.PLAYING || state == CardState.PAUSED) {
                    PlayingMark(isPlaying = state == CardState.PLAYING, color = NameColor)
                }
                Text(text = stateText, style = MaterialTheme.typography.labelMedium, color = NameColor)
            }
        }
    }
}

@Composable
private fun CardMenuButton(name: String, menu: CardMenu, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier.padding(4.dp)) {
        IconButton(onClick = { expanded = true }) {
            Icon(
                imageVector = Icons.Rounded.MoreVert,
                contentDescription = stringResource(R.string.home_more_options, name),
                tint = NameColor,
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.32f), CircleShape)
                    .padding(4.dp),
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_action_delete)) },
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                onClick = {
                    expanded = false
                    menu.onDelete()
                },
                modifier = Modifier.testTag(HomeTestTags.DELETE),
            )
        }
    }
}

/**
 * Three bars: they breathe slowly while the scene plays and rest when it is paused or when the
 * system's animations are off. Their heights are read while drawing, so nothing recomposes.
 */
@Composable
private fun PlayingMark(isPlaying: Boolean, color: Color) {
    val moves = isPlaying && !rememberAnimationsOff()
    if (!moves) {
        Canvas(Modifier.size(MARK_SIZE)) { drawBars(color, REST_HEIGHTS, alpha = if (isPlaying) 1f else 0.7f) }
        return
    }
    val transition = rememberInfiniteTransition(label = "PlayingMark")
    val heights = List(3) { bar ->
        transition.animateFloat(
            initialValue = 0.3f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(BAR_DURATIONS[bar], easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
                initialStartOffset = StartOffset(bar * 180),
            ),
            label = "Bar$bar",
        )
    }
    Canvas(Modifier.size(MARK_SIZE)) { drawBars(color, heights.map { it.value }, alpha = 1f) }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBars(color: Color, heights: List<Float>, alpha: Float) {
    val gap = size.width * 0.18f
    val barWidth = (size.width - gap * (heights.size - 1)) / heights.size
    heights.forEachIndexed { index, height ->
        val barHeight = size.height * height
        drawRoundRect(
            color = color,
            topLeft = Offset(index * (barWidth + gap), size.height - barHeight),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barWidth / 2),
            alpha = alpha,
        )
    }
}

/** True when the user turned animations off in the system settings; follows changes live. */
@Composable
private fun rememberAnimationsOff(): Boolean {
    val context = LocalContext.current
    var off by remember(context) { mutableStateOf(context.animationsOff()) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                off = context.animationsOff()
            }
        }
        val uri = Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE)
        context.contentResolver.registerContentObserver(uri, false, observer)
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return off
}

private fun Context.animationsOff(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** At least [ratio] of the width tall, and taller when a long name or a large font needs it. */
private fun Modifier.minHeightForWidth(ratio: Float) = layout { measurable, constraints ->
    val minHeight = (constraints.maxWidth * ratio).roundToInt().coerceAtMost(constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minHeight = minHeight.coerceAtLeast(constraints.minHeight)))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** Height to width. */
private const val COVER_ASPECT = 1.08f
private val NAME_FADE = 28.dp
private val MARK_SIZE = 12.dp
private val REST_HEIGHTS = listOf(0.45f, 0.8f, 0.6f)
private val BAR_DURATIONS = listOf(900, 1150, 780)
