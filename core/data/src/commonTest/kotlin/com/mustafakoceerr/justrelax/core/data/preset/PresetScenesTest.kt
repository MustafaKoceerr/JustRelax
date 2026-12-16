package com.mustafakoceerr.justrelax.core.data.preset

import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PresetScenesTest {

    private val all = PresetScenes.all

    @Test
    fun hasNineteenScenes_withUniqueIds_inEveryMood() {
        assertEquals(19, all.size)
        assertEquals(all.size, all.map { it.id }.toSet().size)
        assertEquals(setOf(SceneMood.SLEEP, SceneMood.FOCUS, SceneMood.UNWIND), all.map { it.mood }.toSet())
        assertEquals(mapOf(SceneMood.SLEEP to 7, SceneMood.FOCUS to 6, SceneMood.UNWIND to 6), all.groupingBy { it.mood }.eachCount())
    }

    @Test
    fun everyScene_playsAtLeastOneBed_andAtMostTenLayers() {
        all.forEach { preset ->
            assertTrue(preset.scene.beds.isNotEmpty(), "${preset.id} has no bed")
            assertTrue(preset.scene.layers.size <= 10, "${preset.id} has too many layers")
        }
    }

    @Test
    fun theLongRareEvents_areRare() {
        val rare = setOf("rain_thunder", "owl", "foghorn", "city_bells", "zen_tibetan_bowl")
        all.flatMap { it.scene.events }.forEach { event ->
            val expected = if (event.soundId in rare) EventFrequency.RARE else EventFrequency.NORMAL
            assertEquals(expected, event.frequency, event.soundId)
        }
    }

    @Test
    fun theTentRainScene_isBuiltAsPlanned() {
        val tent = all.first { it.id == "tent_rain" }.scene

        assertEquals(Layer.Bed("rain_tent", 0.7f), tent.layer("rain_tent"))
        assertEquals(listOf("rain_tent", "nature_crickets"), tent.beds.map { it.soundId })
        assertEquals(listOf("rain_thunder"), tent.events.map { it.soundId })
    }
}
