package com.mustafakoceerr.justrelax.feature.home.cover

import androidx.compose.ui.graphics.Color
import com.mustafakoceerr.justrelax.feature.home.cover.Prop.Companion.FREE
import com.mustafakoceerr.justrelax.feature.home.cover.Prop.Companion.ON_SILL
import com.mustafakoceerr.justrelax.feature.home.cover.RidgeShape.CLOUDS
import com.mustafakoceerr.justrelax.feature.home.cover.RidgeShape.FLAT
import com.mustafakoceerr.justrelax.feature.home.cover.RidgeShape.HILLS
import com.mustafakoceerr.justrelax.feature.home.cover.RidgeShape.PINES
import com.mustafakoceerr.justrelax.feature.home.cover.RidgeShape.SKYLINE
import com.mustafakoceerr.justrelax.feature.home.cover.RidgeShape.WAVES

/**
 * The ready-made scenes' covers. Sleep scenes are night blues and plums, focus scenes look out of
 * a window or over a city at dusk, unwind scenes are warm sunsets and green days; each keeps one
 * warm light from the icon. An unknown id gets the icon's own sunset.
 */
internal fun presetCover(id: String): Cover = PresetCovers[id] ?: IconSunset

private fun c(hex: Long) = Color(hex)

internal val IconSunset = Cover(
    sky = listOf(c(0xFF2B1E15), c(0xFF4A3020), c(0xFF8A5530)),
    orb = Orb(OrbKind.SLICED_SUN, x = 0.5f, y = 0.4f, radius = 0.24f, glow = 0.4f),
    stars = 4,
    ridges = listOf(
        Ridge(WAVES, top = 0.68f, color = c(0xFF4A2E1F), amplitude = 0.018f, waves = 1.5f, phase = 0.1f),
        Ridge(WAVES, top = 0.8f, color = c(0xFF22160F), amplitude = 0.02f, waves = 1.2f, phase = 0.6f),
    ),
)

internal val PresetCovers: Map<String, Cover> = mapOf(
    // Sleep
    "tent_rain" to Cover(
        sky = listOf(c(0xFF1C2232), c(0xFF353A52), c(0xFF5E5466)),
        orb = Orb(OrbKind.MOON, x = 0.76f, y = 0.2f, radius = 0.07f, glow = 0.25f),
        weather = Weather.RAIN,
        ridges = listOf(
            Ridge(HILLS, top = 0.56f, color = c(0xFF383A50), amplitude = 0.03f, waves = 1.1f, phase = 0.2f),
            Ridge(HILLS, top = 0.67f, color = c(0xFF262839), amplitude = 0.025f, waves = 0.9f, phase = 0.55f),
            Ridge(HILLS, top = 0.82f, color = c(0xFF14151E), amplitude = 0.02f, waves = 1.3f, phase = 0.1f),
        ),
        props = listOf(Prop(PropKind.TENT, x = 0.38f, on = 1, size = 0.3f)),
        seed = 1,
    ),
    "winter_sea" to Cover(
        sky = listOf(c(0xFF121A28), c(0xFF22344A), c(0xFF4C6176)),
        orb = Orb(OrbKind.MOON, x = 0.24f, y = 0.22f, radius = 0.06f, glow = 0.2f),
        weather = Weather.DRIZZLE,
        ridges = listOf(
            Ridge(WAVES, top = 0.6f, color = c(0xFF2E485C), amplitude = 0.015f, waves = 3f),
            Ridge(WAVES, top = 0.69f, color = c(0xFF1F3446), amplitude = 0.02f, waves = 2.2f, phase = 0.3f),
            Ridge(WAVES, top = 0.82f, color = c(0xFF0F1B27), amplitude = 0.025f, waves = 1.6f, phase = 0.7f),
        ),
        props = listOf(Prop(PropKind.SHIP, x = 0.6f, on = 0, size = 0.36f)),
        seed = 2,
    ),
    "snow_cabin" to Cover(
        sky = listOf(c(0xFF19213A), c(0xFF323F68), c(0xFF7480A3)),
        weather = Weather.SNOW,
        ridges = listOf(
            Ridge(HILLS, top = 0.58f, color = c(0xFFB9C4DA), amplitude = 0.03f, waves = 0.8f, phase = 0.1f),
            Ridge(HILLS, top = 0.68f, color = c(0xFF8E9AB8), amplitude = 0.02f, waves = 0.7f, phase = 0.4f),
            Ridge(PINES, top = 0.8f, color = c(0xFF18203A), amplitude = 0.035f, waves = 1.2f, phase = 0.2f),
        ),
        props = listOf(Prop(PropKind.CABIN, x = 0.6f, on = 1, size = 0.34f)),
        seed = 3,
    ),
    "deep_sleep" to Cover(
        sky = listOf(c(0xFF0D0F1E), c(0xFF1B1A33), c(0xFF342B4A)),
        orb = Orb(OrbKind.CRESCENT, x = 0.5f, y = 0.36f, radius = 0.17f, glow = 0.3f),
        stars = 16,
        ridges = listOf(
            Ridge(WAVES, top = 0.66f, color = c(0xFF2C2643), amplitude = 0.018f, waves = 1.5f),
            Ridge(WAVES, top = 0.75f, color = c(0xFF201C33), amplitude = 0.02f, waves = 1.3f, phase = 0.45f),
            Ridge(WAVES, top = 0.85f, color = c(0xFF13111D), amplitude = 0.02f, waves = 1.1f, phase = 0.2f),
        ),
        seed = 4,
    ),
    "river_night" to Cover(
        sky = listOf(c(0xFF0F1925), c(0xFF1E2F3F), c(0xFF3B4E57)),
        orb = Orb(OrbKind.MOON, x = 0.3f, y = 0.22f, radius = 0.075f),
        stars = 9,
        ridges = listOf(
            Ridge(PINES, top = 0.52f, color = c(0xFF1C2A31), amplitude = 0.04f, waves = 1.6f, phase = 0.3f),
            Ridge(HILLS, top = 0.86f, color = c(0xFF0C1317), amplitude = 0.02f, waves = 1f, phase = 0.6f),
        ),
        props = listOf(
            Prop(PropKind.STREAM, x = 0.5f, on = 0, size = 0.5f),
            Prop(PropKind.FIREFLIES, x = 0.5f, on = 0, size = 0.28f),
        ),
        seed = 5,
    ),
    "night_drive" to Cover(
        sky = listOf(c(0xFF1A1525), c(0xFF38283F), c(0xFF744654)),
        weather = Weather.RAIN,
        ridges = listOf(
            Ridge(SKYLINE, top = 0.58f, color = c(0xFF2B2137), amplitude = 0.12f, lights = Light.Apricot.copy(alpha = 0.55f)),
            Ridge(HILLS, top = 0.7f, color = c(0xFF1D1727), amplitude = 0.015f, waves = 0.8f),
            Ridge(FLAT, top = 0.8f, color = c(0xFF100D15)),
        ),
        props = listOf(Prop(PropKind.CAR, x = 0.52f, on = 1, size = 0.3f)),
        seed = 6,
    ),
    "lullaby" to Cover(
        sky = listOf(c(0xFF292047), c(0xFF574573), c(0xFFAD86A3)),
        orb = Orb(OrbKind.CRESCENT, x = 0.72f, y = 0.3f, radius = 0.11f),
        stars = 10,
        ridges = listOf(
            Ridge(CLOUDS, top = 0.64f, color = c(0xFFD6B6CA), amplitude = 0.05f, waves = 1.4f),
            Ridge(CLOUDS, top = 0.74f, color = c(0xFF9A7BA5), amplitude = 0.05f, waves = 1.2f, phase = 0.4f),
            Ridge(CLOUDS, top = 0.85f, color = c(0xFF372A4B), amplitude = 0.05f, waves = 1f, phase = 0.7f),
        ),
        props = listOf(Prop(PropKind.STAR_MOBILE, on = FREE, size = 0.3f)),
        seed = 7,
    ),
    // Focus
    "rainy_cafe" to Cover(
        sky = listOf(c(0xFF2A3341), c(0xFF4C5766), c(0xFF887B75)),
        weather = Weather.DROPS,
        ridges = listOf(Ridge(SKYLINE, top = 0.5f, color = c(0xFF394150), amplitude = 0.2f, lights = Light.Apricot.copy(alpha = 0.7f))),
        window = Window(frame = c(0xFF2A1C15)),
        props = listOf(Prop(PropKind.CUP, x = 0.32f, on = ON_SILL, size = 0.2f)),
        seed = 8,
    ),
    "night_library" to Cover(
        sky = listOf(c(0xFF121A2F), c(0xFF242E4C), c(0xFF3E4566)),
        orb = Orb(OrbKind.MOON, x = 0.6f, y = 0.27f, radius = 0.07f),
        stars = 8,
        ridges = listOf(Ridge(PINES, top = 0.55f, color = c(0xFF1B223B), amplitude = 0.035f, waves = 1.5f)),
        window = Window(frame = c(0xFF1F1712), arched = true),
        props = listOf(Prop(PropKind.BOOKS, x = 0.16f, on = ON_SILL, size = 0.36f)),
        seed = 9,
    ),
    "night_train" to Cover(
        sky = listOf(c(0xFF14192D), c(0xFF2D2E4E), c(0xFF684E66)),
        orb = Orb(OrbKind.MOON, x = 0.22f, y = 0.22f, radius = 0.065f),
        stars = 7,
        weather = Weather.DRIZZLE,
        ridges = listOf(
            Ridge(HILLS, top = 0.52f, color = c(0xFF2A2A44), amplitude = 0.035f, waves = 1f, phase = 0.2f),
            Ridge(FLAT, top = 0.68f, color = c(0xFF1B1B2E)),
            Ridge(HILLS, top = 0.83f, color = c(0xFF10101B), amplitude = 0.02f, waves = 1.4f),
        ),
        props = listOf(Prop(PropKind.TRAIN, on = 1, size = 0.34f)),
        seed = 10,
    ),
    "night_flight" to Cover(
        sky = listOf(c(0xFF0B1125), c(0xFF1C294B), c(0xFF484B76)),
        orb = Orb(OrbKind.CRESCENT, x = 0.28f, y = 0.24f, radius = 0.08f),
        stars = 18,
        ridges = listOf(
            Ridge(CLOUDS, top = 0.64f, color = c(0xFF3A436E), amplitude = 0.045f, waves = 1.6f),
            Ridge(CLOUDS, top = 0.75f, color = c(0xFF283056), amplitude = 0.05f, waves = 1.3f, phase = 0.3f),
            Ridge(CLOUDS, top = 0.87f, color = c(0xFF151A33), amplitude = 0.05f, waves = 1.1f, phase = 0.6f),
        ),
        props = listOf(Prop(PropKind.WING, x = 0.52f, on = FREE, y = 0.5f, size = 0.6f)),
        seed = 11,
    ),
    "lofi_study" to Cover(
        sky = listOf(c(0xFF3B2A58), c(0xFFB85C78), c(0xFFF0A46C)),
        orb = Orb(OrbKind.SLICED_SUN, x = 0.5f, y = 0.47f, radius = 0.13f, glow = 0.45f),
        ridges = listOf(Ridge(SKYLINE, top = 0.54f, color = c(0xFF2A2040), amplitude = 0.14f, lights = Light.Pale.copy(alpha = 0.55f))),
        window = Window(frame = c(0xFF231A2D)),
        props = listOf(
            Prop(PropKind.LAMP, x = 0.3f, on = ON_SILL, size = 0.3f),
            Prop(PropKind.PLANT, x = 0.74f, on = ON_SILL, size = 0.22f),
        ),
        seed = 12,
    ),
    "late_office" to Cover(
        sky = listOf(c(0xFF1C192F), c(0xFF392E54), c(0xFF835A74)),
        stars = 5,
        ridges = listOf(
            Ridge(SKYLINE, top = 0.42f, color = c(0xFF332E4C), amplitude = 0.2f, lights = Light.Apricot.copy(alpha = 0.45f)),
            Ridge(SKYLINE, top = 0.6f, color = c(0xFF221F38), amplitude = 0.16f, lights = Light.Pale.copy(alpha = 0.7f)),
            Ridge(FLAT, top = 0.82f, color = c(0xFF12101E)),
        ),
        seed = 13,
    ),
    // Unwind
    "summer_camp" to Cover(
        sky = listOf(c(0xFF38223F), c(0xFFAA5268), c(0xFFEE9E67)),
        orb = Orb(OrbKind.SUN, x = 0.72f, y = 0.48f, radius = 0.1f, glow = 0.45f),
        stars = 3,
        ridges = listOf(
            Ridge(PINES, top = 0.56f, color = c(0xFF5A2D45), amplitude = 0.04f, waves = 1.4f, phase = 0.1f),
            Ridge(PINES, top = 0.67f, color = c(0xFF381D31), amplitude = 0.045f, waves = 1.1f, phase = 0.5f),
            Ridge(HILLS, top = 0.8f, color = c(0xFF1C111E), amplitude = 0.015f, waves = 0.8f),
        ),
        props = listOf(
            Prop(PropKind.CAMPFIRE, x = 0.36f, on = 1, size = 0.22f),
            Prop(PropKind.FIREFLIES, x = 0.5f, on = 1, size = 0.2f),
        ),
        seed = 14,
    ),
    "beach_morning" to Cover(
        sky = listOf(c(0xFF8DB1C6), c(0xFFF0C4A6), c(0xFFFFDAB2)),
        orb = Orb(OrbKind.SLICED_SUN, x = 0.5f, y = 0.55f, radius = 0.15f, glow = 0.5f),
        ridges = listOf(
            Ridge(WAVES, top = 0.62f, color = c(0xFF6C90A5), amplitude = 0.012f, waves = 3f),
            Ridge(WAVES, top = 0.71f, color = c(0xFF4B6F84), amplitude = 0.018f, waves = 2.2f, phase = 0.4f),
            Ridge(WAVES, top = 0.83f, color = c(0xFF243B4B), amplitude = 0.022f, waves = 1.6f, phase = 0.15f),
        ),
        props = listOf(Prop(PropKind.GULLS, x = 0.3f, on = FREE, y = 0.2f, size = 0.3f)),
        seed = 15,
    ),
    "forest_creek" to Cover(
        sky = listOf(c(0xFFA6C8B4), c(0xFFD9E5C0), c(0xFFF2E8C6)),
        orb = Orb(OrbKind.SUN, x = 0.28f, y = 0.24f, radius = 0.07f, glow = 0.35f),
        ridges = listOf(
            Ridge(PINES, top = 0.46f, color = c(0xFF7DA68C), amplitude = 0.035f, waves = 1.8f),
            Ridge(PINES, top = 0.57f, color = c(0xFF4C7A63), amplitude = 0.04f, waves = 1.4f, phase = 0.35f),
            Ridge(HILLS, top = 0.85f, color = c(0xFF162D25), amplitude = 0.02f, waves = 1f, phase = 0.2f),
        ),
        props = listOf(Prop(PropKind.STREAM, x = 0.55f, on = 1, size = 0.5f)),
        seed = 16,
    ),
    "rain_piano" to Cover(
        sky = listOf(c(0xFF394354), c(0xFF677083), c(0xFFA29C9E)),
        weather = Weather.RAIN,
        ridges = listOf(
            Ridge(HILLS, top = 0.5f, color = c(0xFF4A5264), amplitude = 0.03f, waves = 1f),
            Ridge(FLAT, top = 0.78f, color = c(0xFF181412)),
        ),
        props = listOf(Prop(PropKind.PIANO, on = 0, y = 0.6f, size = 0.6f)),
        seed = 17,
    ),
    "waterfall_meadow" to Cover(
        sky = listOf(c(0xFF9AC3D6), c(0xFFD5E2D0), c(0xFFEDE3C2)),
        orb = Orb(OrbKind.SUN, x = 0.8f, y = 0.18f, radius = 0.065f, glow = 0.35f),
        ridges = listOf(
            Ridge(HILLS, top = 0.63f, color = c(0xFF8AB27C), amplitude = 0.02f, waves = 0.9f),
            Ridge(HILLS, top = 0.73f, color = c(0xFF5B8B59), amplitude = 0.02f, waves = 1.1f, phase = 0.4f),
            Ridge(HILLS, top = 0.85f, color = c(0xFF203C28), amplitude = 0.02f, waves = 0.9f, phase = 0.1f),
        ),
        props = listOf(
            Prop(PropKind.WATERFALL, x = 0.5f, on = FREE, y = 0.24f, size = 0.4f),
            Prop(PropKind.FLOWERS, x = 0.5f, on = 0, size = 0.3f),
        ),
        seed = 18,
    ),
    "meditation" to Cover(
        sky = listOf(c(0xFF2B1E15), c(0xFF5A3A28), c(0xFFA8622F)),
        orb = Orb(OrbKind.SLICED_SUN, x = 0.5f, y = 0.38f, radius = 0.2f, glow = 0.4f),
        stars = 4,
        ridges = listOf(
            Ridge(WAVES, top = 0.7f, color = c(0xFF4A2E1F), amplitude = 0.015f, waves = 1.4f, phase = 0.2f),
            Ridge(WAVES, top = 0.84f, color = c(0xFF1E140E), amplitude = 0.018f, waves = 1.1f, phase = 0.6f),
        ),
        props = listOf(Prop(PropKind.BOWL, x = 0.5f, on = 0, size = 0.24f)),
        seed = 19,
    ),
)
