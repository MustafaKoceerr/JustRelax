package com.mustafakoceerr.justrelax.feature.scene.components

import android.icu.text.MeasureFormat
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import com.mustafakoceerr.justrelax.core.ui.util.presetSceneName
import java.util.Locale

/** The scene's own name, or [fallback] when the mix is nothing saved or ready-made. */
@Composable
internal fun sceneName(presetId: String?, savedName: String?, fallback: String): String = when {
    savedName != null -> savedName
    presetId != null -> presetSceneName(presetId)
    else -> fallback
}

/** "12 minutes 30 seconds" in the app's language, for TalkBack; the screen shows "12:30". */
@Composable
internal fun spokenDuration(totalSeconds: Long): String {
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val format = remember(locale) { MeasureFormat.getInstance(locale, MeasureFormat.FormatWidth.WIDE) }
    val total = totalSeconds.coerceAtLeast(0)
    val parts = buildList {
        if (total / 3_600 > 0) add(Measure(total / 3_600, MeasureUnit.HOUR))
        if (total % 3_600 / 60 > 0) add(Measure(total % 3_600 / 60, MeasureUnit.MINUTE))
        if (total % 60 > 0 || isEmpty()) add(Measure(total % 60, MeasureUnit.SECOND))
    }
    return format.formatMeasures(*parts.toTypedArray())
}
