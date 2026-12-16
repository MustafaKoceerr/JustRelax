package com.mustafakoceerr.justrelax.feature.home.cover

import androidx.compose.ui.graphics.Color

/**
 * A saved scene's cover: the icon's sliced sun over soft waves, in one of a few palettes, with the
 * sun's place and the waves' rhythm taken from [seed] (made from the scene's name). The same scene
 * always looks the same.
 */
internal fun savedCover(seed: Long): Cover {
    val random = Seeded((seed xor (seed ushr 32)).toInt() * 101 + 11)
    val palette = SavedPalettes[(random.next() * SavedPalettes.size).toInt().coerceAtMost(SavedPalettes.lastIndex)]
    val night = palette.night
    return Cover(
        sky = palette.sky,
        orb = Orb(
            kind = if (night) OrbKind.CRESCENT else OrbKind.SLICED_SUN,
            x = 0.3f + random.next() * 0.4f,
            y = 0.3f + random.next() * 0.12f,
            radius = if (night) 0.12f else 0.16f + random.next() * 0.05f,
        ),
        stars = if (night) 10 else 3,
        ridges = palette.waves.mapIndexed { index, color ->
            Ridge(
                RidgeShape.WAVES,
                top = 0.62f + index * 0.1f,
                color = color,
                amplitude = 0.014f + random.next() * 0.012f,
                waves = 1f + random.next() * 1.2f,
                phase = random.next(),
            )
        },
        seed = random.next().times(1000).toInt(),
    )
}

private class Palette(val sky: List<Color>, val waves: List<Color>, val night: Boolean = false)

private val SavedPalettes = listOf(
    // The icon's dusk.
    Palette(listOf(Color(0xFF2B1E15), Color(0xFF4A3020), Color(0xFF8A5530)), listOf(Color(0xFF6A4128), Color(0xFF452A1B), Color(0xFF20150E))),
    // Rose evening.
    Palette(listOf(Color(0xFF3A2540), Color(0xFF8E4D66), Color(0xFFE29A78)), listOf(Color(0xFF7A4560), Color(0xFF52304A), Color(0xFF251626))),
    // Sea blue.
    Palette(listOf(Color(0xFF16263A), Color(0xFF2F4D66), Color(0xFF7D8E98)), listOf(Color(0xFF3A5A70), Color(0xFF26404F), Color(0xFF101D27))),
    // Moss.
    Palette(listOf(Color(0xFF1F2B22), Color(0xFF3F5640), Color(0xFF9A9466)), listOf(Color(0xFF4E6A4C), Color(0xFF334834), Color(0xFF15211A))),
    // Night violet.
    Palette(listOf(Color(0xFF11112A), Color(0xFF26244A), Color(0xFF4B3C66)), listOf(Color(0xFF332D55), Color(0xFF221E3C), Color(0xFF110F20)), night = true),
)
