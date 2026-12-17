package com.mustafakoceerr.justrelax.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackStackTest {

    @Test
    fun navigate_pushesOnTop() {
        val backStack = mutableListOf<Route>(Route.Main)

        backStack.navigate(Route.Settings)

        assertEquals(listOf<Route>(Route.Main, Route.Settings), backStack)
    }

    @Test
    fun navigatingToTheCurrentRoute_doesNotDuplicateIt() {
        val backStack = mutableListOf<Route>(Route.Main, Route.Settings)

        backStack.navigate(Route.Settings)

        assertEquals(listOf<Route>(Route.Main, Route.Settings), backStack)
    }

    @Test
    fun resetTo_clearsHistory() {
        val backStack = mutableListOf<Route>(Route.Splash, Route.Settings)

        backStack.resetTo(Route.Main)

        assertEquals(listOf<Route>(Route.Main), backStack)
    }

    @Test
    fun goBack_popsTheTopRoute() {
        val backStack = mutableListOf<Route>(Route.Main, Route.Settings)

        assertTrue(backStack.goBack())
        assertEquals(listOf<Route>(Route.Main), backStack)
    }

    @Test
    fun goBack_neverRemovesTheRoot() {
        val backStack = mutableListOf<Route>(Route.Main)

        assertFalse(backStack.goBack())
        assertEquals(listOf<Route>(Route.Main), backStack)
    }

    @Test
    fun freesoundOpenedFromTheSounds_goesBackToThem() {
        val backStack = mutableListOf<Route>(Route.Main)

        backStack.navigate(Route.Freesound)
        backStack.navigate(Route.SoundEditor("/cache/a.ogg", "a"))

        assertTrue(backStack.goBack())
        assertEquals(listOf<Route>(Route.Main, Route.Freesound), backStack)
        assertTrue(backStack.goBack())
        assertEquals(listOf<Route>(Route.Main), backStack)
    }

    @Test
    fun theSplashOpensTheScenes_withoutAnAnswerScreenBetween() {
        val backStack = mutableListOf<Route>(Route.Splash)

        backStack.resetTo(Route.Main)

        assertEquals(listOf<Route>(Route.Main), backStack)
    }

    private val json = Json { serializersModule = Route.serializersModule }
    private val serializer = PolymorphicSerializer(NavKey::class)

    @Test
    fun aSavedRouteIsRestored() {
        val route: NavKey = Route.SoundEditor("/cache/a.ogg", "a")

        val restored = json.decodeFromString(serializer, json.encodeToString(serializer, route))

        assertEquals(route, restored)
    }

    @Test
    fun routesAnEarlierVersionSaved_restoreAsTheSplash_insteadOfCrashing() {
        val prefix = "com.mustafakoceerr.justrelax.navigation.Route."
        for (old in listOf("Consent", "Timer")) {
            val restored = json.decodeFromString(serializer, """{"type":"$prefix$old"}""")

            assertEquals(Route.Splash, restored)
        }
    }
}
