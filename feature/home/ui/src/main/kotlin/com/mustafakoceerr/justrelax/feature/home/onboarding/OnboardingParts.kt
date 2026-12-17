package com.mustafakoceerr.justrelax.feature.home.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mustafakoceerr.justrelax.core.model.PresetScene
import com.mustafakoceerr.justrelax.core.model.SoundIcon
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.ui.components.SoundIconBadge
import com.mustafakoceerr.justrelax.core.ui.components.label
import com.mustafakoceerr.justrelax.core.ui.util.presetSceneName
import com.mustafakoceerr.justrelax.feature.home.HomeTestTags
import com.mustafakoceerr.justrelax.feature.home.components.NameColor
import com.mustafakoceerr.justrelax.feature.home.cover.coverArt
import com.mustafakoceerr.justrelax.feature.home.cover.presetCover
import com.mustafakoceerr.justrelax.feature.home.title
import com.mustafakoceerr.justrelax.feature.home.ui.R

/** Three scenes' covers that fan out like cards in a hand. */
@Composable
internal fun ScenesPicture() {
    val open = remember { Animatable(0f) }
    LaunchedEffect(Unit) { open.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow)) }

    Box(modifier = Modifier.height(260.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
        FannedCover("night_train", side = -1f, open = open::value)
        FannedCover("rainy_cafe", side = 1f, open = open::value)
        FannedCover("tent_rain", side = 0f, open = open::value)
    }
}

@Composable
private fun FannedCover(id: String, side: Float, open: () -> Float) {
    Box(
        modifier = Modifier
            .size(width = 164.dp, height = 220.dp)
            .graphicsLayer {
                val isFront = side == 0f
                translationX = side * 76.dp.toPx() * open()
                rotationZ = side * 10f * open()
                val scale = if (isFront) 1f else 0.86f
                scaleX = scale
                scaleY = scale
                shadowElevation = 8.dp.toPx()
                shape = CoverShape
                clip = true
            }
            .coverArt(remember(id) { presetCover(id) }),
    )
}

/** A scene's sounds with levels that drift, and one sound that comes now and then. */
@Composable
internal fun MixPicture() {
    val transition = rememberInfiniteTransition(label = "Mix")
    val levels = listOf(0.55f to 0.85f, 0.25f to 0.5f, 0.3f to 0.6f).mapIndexed { index, (from, to) ->
        transition.animateFloat(
            initialValue = from,
            targetValue = to,
            animationSpec = infiniteRepeatable(tween(2_200 + index * 500, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(index * 300)),
            label = "Level$index",
        )
    }
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.widthIn(max = 340.dp).fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(presetSceneName("tent_rain"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            LevelRow(SoundIcon.RAIN, levels[0])
            LevelRow(SoundIcon.INSECT, levels[1])
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LevelRow(SoundIcon.THUNDER, levels[2])
                Row(modifier = Modifier.padding(start = 48.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EventFrequency.entries.forEach { FrequencyPill(it.label(), isSelected = it == EventFrequency.RARE) }
                }
            }
        }
    }
}

@Composable
private fun LevelRow(icon: SoundIcon, level: State<Float>) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val fill = MaterialTheme.colorScheme.primary
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SoundIconBadge(icon = icon, borderColor = MaterialTheme.colorScheme.primary, tint = MaterialTheme.colorScheme.onSurface)
        // Read while drawing: the moving level never recomposes the row.
        Box(
            Modifier.weight(1f).height(10.dp).drawBehind {
                val corner = CornerRadius(size.height / 2)
                drawRoundRect(track, cornerRadius = corner)
                drawRoundRect(fill, size = Size(size.width * level.value, size.height), cornerRadius = corner)
            },
        )
    }
}

@Composable
private fun FrequencyPill(text: String, isSelected: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
        maxLines = 1,
        modifier = Modifier
            .background(if (isSelected) colors.primary else colors.surfaceContainerHighest, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** A mood and the scene that answers it, beside the scene's cover; a tap starts it. */
@Composable
internal fun ChoiceCard(preset: PresetScene, isStarting: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val cover = remember(preset.id) { presetCover(preset.id) }
    // The picture is on the far side; it melts into the card's colour, where the text is.
    val fade = remember(cover) { Brush.horizontalGradient(0f to cover.shade, 0.6f to cover.shade.copy(alpha = 0f)) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .clip(MaterialTheme.shapes.large)
            .background(cover.shade)
            .clickable(enabled = enabled, onClickLabel = stringResource(R.string.home_action_play), role = Role.Button, onClick = onClick)
            .testTag(HomeTestTags.choice(preset.id)),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.matchParentSize(), contentAlignment = Alignment.CenterEnd) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(0.55f).clipToBounds().graphicsLayer().coverArt(cover).background(fade))
        }
        Row(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f).padding(end = 72.dp)) {
                Text(preset.mood.title(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = NameColor)
                Text(presetSceneName(preset.id), style = MaterialTheme.typography.bodyMedium, color = NameColor)
            }
            Box(
                modifier = Modifier.size(44.dp).background(Color.Black.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (isStarting) {
                    CircularProgressIndicator(color = NameColor, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
                } else {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = NameColor)
                }
            }
        }
    }
}

private val CoverShape = RoundedCornerShape(24.dp)
