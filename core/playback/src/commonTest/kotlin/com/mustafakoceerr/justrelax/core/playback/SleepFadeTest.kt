package com.mustafakoceerr.justrelax.core.playback

import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.playback.soundscape.PlayableLayer
import com.mustafakoceerr.justrelax.core.playback.soundscape.PlayableScene
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SleepFadeTest {

    @Test
    fun theWindow_isAThirdOfTheTimer_atMostTenMinutes() {
        assertEquals(20.0, SleepFade.windowSeconds(60))
        assertEquals(600.0, SleepFade.windowSeconds(30 * 60))
        assertEquals(600.0, SleepFade.windowSeconds(8 * 60 * 60))
    }

    @Test
    fun beforeTheWindow_nothingChanges() {
        assertEquals(SleepFade.AWAKE, SleepFade.at(remainingSeconds = 3600.0, totalSeconds = 3600))
        assertEquals(SleepFade.AWAKE, SleepFade.at(remainingSeconds = 600.0, totalSeconds = 3600))
        assertEquals(SleepFade.AWAKE, SleepFade.at(remainingSeconds = 21.0, totalSeconds = 60))
    }

    @Test
    fun theFirstHalfOfTheWindow_isDrowsy_andTheSecondHalfAsleep() {
        assertEquals(SleepStage.DROWSY, SleepFade.at(599.0, 3600).stage)
        assertEquals(SleepStage.DROWSY, SleepFade.at(301.0, 3600).stage)
        assertEquals(SleepStage.ASLEEP, SleepFade.at(300.0, 3600).stage)
        assertEquals(SleepStage.ASLEEP, SleepFade.at(1.0, 3600).stage)
        assertEquals(SleepStage.DROWSY, SleepFade.at(15.0, 60).stage)
        assertEquals(SleepStage.ASLEEP, SleepFade.at(5.0, 60).stage)
    }

    @Test
    fun theVolume_fallsFromFullToSilence_withoutAJump() {
        val total = 60L
        val samples = (0..2000).map { i -> SleepFade.at(20.0 - i * 0.01, total).volume }

        assertEquals(1f, samples.first())
        assertEquals(0f, samples.last())
        samples.zipWithNext().forEach { (a, b) ->
            assertTrue(b <= a, "rises from $a to $b")
            assertTrue(a - b < 0.002f, "jumps from $a to $b")
        }
    }

    @Test
    fun theVolume_isAlreadyWellDown_halfwayThroughTheWindow() {
        val halfway = SleepFade.at(300.0, 3600).volume
        assertTrue(halfway in 0.15f..0.4f, "halfway volume $halfway")
    }

    @Test
    fun theEnd_isSilent() {
        assertEquals(0f, SleepFade.at(0.0, 3600).volume)
        assertEquals(0f, SleepFade.at(-1.0, 3600).volume)
    }

    @Test
    fun anUnsetTimer_changesNothing() {
        assertEquals(SleepFade.AWAKE, SleepFade.at(0.0, 0))
    }

    private val bed = PlayableLayer.Bed("rain", "/rain.ogg", 0.8f)
    private val event = PlayableLayer.Event("owl", listOf("/owl.ogg"), 0.6f, EventFrequency.OFTEN)
    private val scene = PlayableScene(listOf(bed, event))

    @Test
    fun awake_leavesTheSceneAlone() {
        assertEquals(scene, scene.fallingAsleep(SleepStage.AWAKE))
    }

    @Test
    fun drowsy_makesEventsRare_andLeavesBedsAlone() {
        assertEquals(
            PlayableScene(listOf(bed, event.copy(frequency = EventFrequency.RARE))),
            scene.fallingAsleep(SleepStage.DROWSY),
        )
    }

    @Test
    fun asleep_silencesEvents_andLeavesBedsAlone() {
        assertEquals(
            PlayableScene(listOf(bed, event.copy(volume = 0f, frequency = EventFrequency.RARE))),
            scene.fallingAsleep(SleepStage.ASLEEP),
        )
    }
}
