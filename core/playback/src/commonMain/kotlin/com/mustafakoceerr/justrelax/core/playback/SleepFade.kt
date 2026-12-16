package com.mustafakoceerr.justrelax.core.playback

import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.playback.soundscape.PlayableLayer
import com.mustafakoceerr.justrelax.core.playback.soundscape.PlayableScene
import kotlin.math.min

/** How far the scene has fallen asleep with the sleep timer. */
internal enum class SleepStage {
    /** Before the last part of the timer: the scene plays as it is. */
    AWAKE,

    /** The first half of the last part: event sounds (thunder, owls) come rarely. */
    DROWSY,

    /** The second half: event sounds fall silent; only the beds fade on. */
    ASLEEP,
}

/**
 * The scene falls asleep with the listener: in the last part of the sleep timer (a third of it, at
 * most ten minutes) the master volume falls from full to silence and the event sounds thin out.
 *
 * The volume follows `(1 - p)²`, where `p` is the progress through that window. Loudness is heard
 * roughly as the square root of the amplitude, so this sounds like a steady, even fade rather than
 * one that lingers loud and then drops away at the end; it also reaches true silence.
 */
internal data class SleepFade(val volume: Float, val stage: SleepStage) {

    companion object {
        val AWAKE = SleepFade(1f, SleepStage.AWAKE)

        private const val MAX_WINDOW_SECONDS = 10 * 60.0

        fun windowSeconds(totalSeconds: Long): Double = min(totalSeconds / 3.0, MAX_WINDOW_SECONDS)

        /** @param remainingSeconds may be fractional, so the fade can move between the timer's ticks */
        fun at(remainingSeconds: Double, totalSeconds: Long): SleepFade {
            val window = windowSeconds(totalSeconds)
            if (window <= 0.0 || remainingSeconds >= window) return AWAKE
            val left = (remainingSeconds / window).coerceAtLeast(0.0) // 1 at the window's start, 0 at the end
            val stage = if (left > 0.5) SleepStage.DROWSY else SleepStage.ASLEEP
            return SleepFade((left * left).toFloat(), stage)
        }
    }
}

/**
 * The scene as the engine should play it at [stage]. A silenced event keeps its place so a clip
 * already sounding finishes naturally instead of being cut off.
 */
internal fun PlayableScene.fallingAsleep(stage: SleepStage): PlayableScene = when (stage) {
    SleepStage.AWAKE -> this
    SleepStage.DROWSY -> mapEvents { it.copy(frequency = EventFrequency.RARE) }
    SleepStage.ASLEEP -> mapEvents { it.copy(volume = 0f, frequency = EventFrequency.RARE) }
}

private fun PlayableScene.mapEvents(transform: (PlayableLayer.Event) -> PlayableLayer.Event) =
    PlayableScene(layers.map { if (it is PlayableLayer.Event) transform(it) else it })
