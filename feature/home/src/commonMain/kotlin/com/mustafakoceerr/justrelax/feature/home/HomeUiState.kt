package com.mustafakoceerr.justrelax.feature.home

import com.mustafakoceerr.justrelax.core.model.PresetScene
import com.mustafakoceerr.justrelax.core.model.SceneMood

/** The greeting on top of the screen, for the hour it was opened. */
enum class Greeting { MORNING, AFTERNOON, EVENING, NIGHT }

/** [hour] is 0–23 in the device's time zone. */
fun greetingAt(hour: Int): Greeting = when (hour) {
    in 5..11 -> Greeting.MORNING
    in 12..16 -> Greeting.AFTERNOON
    in 17..21 -> Greeting.EVENING
    else -> Greeting.NIGHT
}

/** The ready-made scenes of one mood, in the order they are shown. */
data class PresetGroup(val mood: SceneMood, val presets: List<PresetScene>)

/** The ready-made scene that is in the player, playing or paused. */
data class CurrentPreset(val id: String, val isPlaying: Boolean)

/** A one-off message for the home screen; each platform turns it into its own text. */
sealed interface HomeMessage {
    /** None of the scene's sounds could be prepared; what played before goes on. */
    data object PlayFailed : HomeMessage
}

data class HomeUiState(
    val greeting: Greeting = Greeting.MORNING,
    val groups: List<PresetGroup> = emptyList(),
    val current: CurrentPreset? = null,
    /** The ready-made scene whose sounds are being prepared after a tap. */
    val preparingId: String? = null,
    val message: HomeMessage? = null,
) {
    /**
     * The saved scene to show as playing, given the one the saved scenes report ([fromSaved]). A
     * ready-made scene in the player wins, so two cards with the same sounds never both say so.
     */
    fun savedPlayingMixId(fromSaved: Long?): Long? = fromSaved.takeIf { current == null }
}
