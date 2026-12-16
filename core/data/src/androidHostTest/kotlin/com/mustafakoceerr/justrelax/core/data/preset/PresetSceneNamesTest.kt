package com.mustafakoceerr.justrelax.core.data.preset

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/** core:ui has no tests of its own; this reads its sources to check every preset has a name in every language. */
class PresetSceneNamesTest {

    private val ui = File("../ui/src/main")

    @Test
    fun everyPreset_hasAStringInEveryLanguage() {
        val folders = File(ui, "res").listFiles { file -> file.name.startsWith("values") }.orEmpty()
        assertTrue(folders.size >= 12, "expected the default and 11 translations, found ${folders.size}")
        for (folder in folders) {
            val text = File(folder, "strings.xml").readText()
            for (preset in PresetScenes.all) {
                assertTrue("name=\"preset_${preset.id}\"" in text, "${folder.name} lacks preset_${preset.id}")
            }
        }
    }

    @Test
    fun everyPreset_isMappedByPresetSceneName() {
        val source = File(ui, "kotlin/com/mustafakoceerr/justrelax/core/ui/util/PresetSceneNames.kt").readText()
        for (preset in PresetScenes.all) {
            assertTrue("\"${preset.id}\" -> R.string.preset_${preset.id}" in source, "${preset.id} is not mapped")
        }
    }
}
