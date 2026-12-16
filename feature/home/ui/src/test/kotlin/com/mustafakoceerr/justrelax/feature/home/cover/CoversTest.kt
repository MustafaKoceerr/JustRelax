package com.mustafakoceerr.justrelax.feature.home.cover

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.mustafakoceerr.justrelax.core.data.preset.PresetScenes
import com.mustafakoceerr.justrelax.feature.home.components.NameColor
import com.mustafakoceerr.justrelax.feature.home.components.NameScrimAlpha
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CoversTest {

    @Test
    fun everyPreset_hasItsOwnCover() {
        val ids = PresetScenes.all.map { it.id }
        assertEquals(emptyList(), ids.filterNot { it in PresetCovers })
        assertEquals(ids.size, ids.map { PresetCovers.getValue(it) }.distinct().size)
    }

    @Test
    fun theName_readsAtLeast4point5to1_onEveryCover_whateverIsDrawnBehindIt() {
        val covers = PresetCovers.mapKeys { it.key } + (1L..300L).associate { "saved $it" to savedCover(it) } + ("icon" to IconSunset)
        covers.forEach { (name, cover) ->
            val scrim = cover.shade.copy(alpha = NameScrimAlpha)
            for (behind in listOf(Color.White, Light.Pale, cover.shade, Color.Black)) {
                val ratio = contrast(NameColor, scrim.compositeOver(behind))
                assertTrue(ratio >= 4.5f, "$name over $behind: $ratio")
            }
        }
    }

    @Test
    fun aSavedScenesCover_isStable_andScenesDiffer() {
        assertEquals(savedCover(42), savedCover(42))
        assertTrue((1L..20L).map { savedCover(it) }.distinct().size > 15)
    }

    private fun contrast(a: Color, b: Color): Float {
        val (light, dark) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (light + 0.05f) / (dark + 0.05f)
    }
}
