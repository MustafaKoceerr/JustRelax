package com.mustafakoceerr.justrelax.core.ui.components

import android.graphics.drawable.AnimatedVectorDrawable
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.mustafakoceerr.justrelax.core.ui.R

/**
 * The maker's logo: the crystal ram and the name. Each time it comes into view the ram wakes: its
 * eyes glow, then light runs along the horns (one second, once). With the system's animations off
 * it stays still.
 */
@Composable
fun KocerLabsLogo(modifier: Modifier = Modifier, markSize: Dp = 44.dp) {
    val context = LocalContext.current
    val wordHeight = markSize * WORD_TO_MARK
    val ram = remember(context) { context.getDrawable(R.drawable.kocerlabs_mark_waking) as AnimatedVectorDrawable }
    val isDark = MaterialTheme.colorScheme.background.luminance() < 0.5f

    Row(
        modifier = modifier
            .onVisibilityChanged(minDurationMs = WAKE_DELAY_MS, minFractionVisible = 0.9f) { isVisible ->
                if (isVisible) ram.start() else ram.reset()
            }
            .clearAndSetSemantics { contentDescription = "KocerLabs" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(markSize * 0.22f),
    ) {
        Box(modifier = Modifier.size(markSize), contentAlignment = Alignment.Center) {
            // A view, because only the platform's animated vector draws this file as it was made.
            AndroidView(
                factory = { ImageView(it).apply { setImageDrawable(ram) } },
                modifier = Modifier.requiredSize(markSize / MARK_FRACTION),
            )
        }
        Image(
            painter = painterResource(if (isDark) R.drawable.kocerlabs_wordmark_dark else R.drawable.kocerlabs_wordmark_light),
            contentDescription = null,
            modifier = Modifier.size(width = wordHeight * WORD_ASPECT, height = wordHeight),
        )
    }
}

/** At launch the system's splash fades out over the first frames and would hide the eyes' glow. */
private const val WAKE_DELAY_MS = 250L

/** The drawable leaves a margin for the system splash's mask; the ram itself fills this much of it. */
private const val MARK_FRACTION = 0.633f
private const val WORD_TO_MARK = 0.4f
private const val WORD_ASPECT = 6.94f
