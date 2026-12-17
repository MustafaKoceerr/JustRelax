package com.mustafakoceerr.justrelax.feature.home.cover

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * A scene's cover as data: a sky, a sun or moon, silhouette layers from back to front and a few
 * props. Every cover is drawn from the same parts in the app icon's language (a warm light sliced
 * by soft layered bands), so they read as one family. Positions are fractions of the cover: x of
 * its width, y of its height; sizes are fractions of its shorter side.
 */
@Immutable
internal data class Cover(
    /** Top to horizon. */
    val sky: List<Color>,
    /** Back to front; the last one is the ground the scene's name sits on. */
    val ridges: List<Ridge>,
    val orb: Orb? = null,
    val stars: Int = 0,
    val weather: Weather = Weather.NONE,
    val props: List<Prop> = emptyList(),
    /** Seen through a window from inside; the frame then is the ground. */
    val window: Window? = null,
    /** A seed for the scattered parts (stars, trees, buildings, drops). */
    val seed: Int = 0,
) {
    /** The darkest colour of the ground; the name's scrim is made of it. */
    val shade: Color get() = window?.frame ?: ridges.last().color
}

internal enum class OrbKind { SUN, MOON, CRESCENT, SLICED_SUN }

internal data class Orb(val kind: OrbKind, val x: Float, val y: Float, val radius: Float, val glow: Float = 0.35f)

internal enum class RidgeShape { WAVES, HILLS, PINES, CLOUDS, SKYLINE, FLAT }

/**
 * A silhouette band whose edge is near [top] (a fraction of the height), filled down to the bottom.
 * [amplitude] is the edge's swing (or the trees', clouds' and buildings' scale), [waves] how many
 * crests cross the cover. Skylines light some windows in [lights].
 */
internal data class Ridge(
    val shape: RidgeShape,
    val top: Float,
    val color: Color,
    val amplitude: Float = 0.02f,
    val waves: Float = 1.5f,
    val phase: Float = 0f,
    val lights: Color? = null,
)

internal enum class Weather { NONE, RAIN, DRIZZLE, SNOW, DROPS }

internal enum class PropKind {
    TENT, CABIN, SHIP, CAR, TRAIN, WING, CAMPFIRE, GULLS, PIANO, WATERFALL, BOWL, FIREFLIES, STREAM,
    STAR_MOBILE, FLOWERS, CUP, BOOKS, LAMP, PLANT,
}

/**
 * A prop standing on ridge [on] at [x] (drawn right after that ridge, at [y] if set), at [y] when
 * [on] is [FREE] (drawn before the ridges), or on the window sill when it is [ON_SILL].
 */
internal data class Prop(
    val kind: PropKind,
    val x: Float = 0.5f,
    val on: Int = FREE,
    val size: Float = 0.2f,
    val y: Float = 0f,
) {
    companion object {
        const val FREE = -1
        const val ON_SILL = 99
    }
}

internal data class Window(val frame: Color, val arched: Boolean = false)

/** The warm lights every cover shares, from the icon's sun. */
internal object Light {
    val Pale = Color(0xFFFFE3C4)
    val Peach = Color(0xFFFFCC99)
    val Apricot = Color(0xFFFFC28A)
    val Ember = Color(0xFFF6A86A)
    val Flame = Color(0xFFE98F4E)
    val Rust = Color(0xFFD57A3C)
}
