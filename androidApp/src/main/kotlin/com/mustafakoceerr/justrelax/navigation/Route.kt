package com.mustafakoceerr.justrelax.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

/** Top-level destinations of the app. Serializable so the back stack survives process death. */
@Serializable
sealed interface Route : NavKey {
    @Serializable
    data object Splash : Route

    /** The introduction, at the first start only. */
    @Serializable
    data object Onboarding : Route

    /** Bottom-bar shell hosting the [MainTab]s. */
    @Serializable
    data object Main : Route

    @Serializable
    data object Settings : Route

    @Serializable
    data object Credits : Route

    @Serializable
    data object MySounds : Route

    /** Cuts a new sound out of a file on the device; [origin] is set for a sound found online. */
    @Serializable
    data class SoundEditor(
        val sourcePath: String,
        val suggestedName: String?,
        val origin: EditorOrigin? = null,
    ) : Route

    @Serializable
    data object Freesound : Route

    companion object {
        /** Saves and restores the back stack without reflection. */
        val serializersModule = SerializersModule {
            polymorphic(NavKey::class) {
                subclass(Splash::class)
                subclass(Onboarding::class)
                subclass(Main::class)
                subclass(Settings::class)
                subclass(Credits::class)
                subclass(MySounds::class)
                subclass(SoundEditor::class)
                subclass(Freesound::class)
                // A route an earlier version saved (Consent, Timer) restores as the splash, which opens Main.
                defaultDeserializer { Splash.serializer() }
            }
        }
    }
}

/** The name analytics uses for a destination; never its arguments (paths, names). */
val Route.screenName: String
    get() = when (this) {
        Route.Splash -> "splash"
        Route.Onboarding -> "onboarding"
        Route.Main -> "main"
        Route.Settings -> "settings"
        Route.Credits -> "credits"
        Route.MySounds -> "my_sounds"
        Route.Freesound -> "freesound"
        is Route.SoundEditor -> "sound_editor"
    }

/** Opens [route] on top of the stack, unless it is already the current destination. */
fun <T : NavKey> MutableList<T>.navigate(route: T) {
    if (lastOrNull() != route) add(route)
}

/** Clears the history and makes [route] the only destination (e.g. after the splash). */
fun <T : NavKey> MutableList<T>.resetTo(route: T) {
    clear()
    add(route)
}

/** Pops the current destination. The root is never removed; returns false in that case. */
fun MutableList<out NavKey>.goBack(): Boolean {
    if (size <= 1) return false
    removeAt(lastIndex)
    return true
}
