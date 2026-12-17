package com.mustafakoceerr.justrelax.feature.home.cover

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws [cover] behind the content. The paths and brushes are built once per size and reused for
 * every frame, so scrolling past a cover costs a replay of its drawing, nothing more.
 */
internal fun Modifier.coverArt(cover: Cover): Modifier = drawWithCache {
    val ops = CoverPainter(cover, size).build()
    onDrawBehind { ops.forEach { it() } }
}

private typealias Op = DrawScope.() -> Unit

private class CoverPainter(private val cover: Cover, private val size: Size) {
    private val w = size.width
    private val h = size.height
    /** The unit for sizes: the cover's shorter side. */
    private val u = min(w, h)
    private val skyBrush = Brush.verticalGradient(cover.sky, startY = 0f, endY = h * horizon())
    private val ops = mutableListOf<Op>()

    fun build(): List<Op> {
        sky()
        if (cover.stars > 0) stars()
        cover.orb?.let { orb(it) }
        props(Prop.FREE)
        cover.ridges.forEachIndexed { index, ridge ->
            if (index == cover.ridges.lastIndex && cover.window == null) weather()
            ridge(ridge)
            props(index)
        }
        cover.window?.let { window ->
            window(window)
            props(Prop.ON_SILL)
        }
        return ops
    }

    /** Where the sky's gradient ends: the first ridge's edge. */
    private fun horizon(): Float = (cover.ridges.firstOrNull()?.top ?: 0.6f).coerceIn(0.3f, 0.9f)

    private fun sky() {
        val brush = skyBrush
        ops += { drawRect(brush) }
    }

    private fun stars() {
        val random = Seeded(cover.seed * 31 + 7)
        val stars = List(cover.stars) {
            Triple(Offset(random.next() * w, random.next() * h * 0.42f), u * (0.006f + random.next() * 0.006f), 0.25f + random.next() * 0.4f)
        }
        ops += { stars.forEach { (center, radius, alpha) -> drawCircle(Light.Pale, radius, center, alpha) } }
    }

    private fun orb(orb: Orb) {
        val center = Offset(orb.x * w, orb.y * h)
        val radius = orb.radius * u
        val glow = Brush.radialGradient(
            listOf(Light.Peach.copy(alpha = orb.glow), Light.Peach.copy(alpha = orb.glow * 0.3f), Color.Transparent),
            center = center,
            radius = radius * 3.2f,
        )
        ops += { drawCircle(glow, radius * 3.2f, center) }
        when (orb.kind) {
            OrbKind.MOON -> ops += { drawCircle(Light.Pale, radius, center, alpha = 0.92f) }
            OrbKind.CRESCENT -> {
                val crescent = Path.combine(
                    PathOperation.Difference,
                    Path().apply { addOval(Rect(center, radius)) },
                    Path().apply { addOval(Rect(center + Offset(radius * 0.45f, -radius * 0.2f), radius * 0.86f)) },
                )
                ops += { drawPath(crescent, Light.Pale, alpha = 0.95f) }
            }
            OrbKind.SUN, OrbKind.SLICED_SUN -> {
                val disc = Brush.verticalGradient(
                    listOf(Light.Pale, Light.Peach, Light.Ember, Light.Flame),
                    startY = center.y - radius,
                    endY = center.y + radius,
                )
                ops += { drawCircle(disc, radius, center) }
                if (orb.kind == OrbKind.SLICED_SUN) slices(center, radius)
            }
        }
    }

    /** The icon's soft waves across the lower half of the sun, cut in the sky's own colours. */
    private fun slices(center: Offset, radius: Float) {
        val clip = Path().apply { addOval(Rect(center, radius)) }
        val strokes = listOf(0.08f, 0.42f, 0.72f).map { offset ->
            wavePath(
                y = center.y + radius * offset,
                left = center.x - radius,
                right = center.x + radius,
                amplitude = radius * 0.06f,
                waves = 1.5f,
                phase = offset,
            )
        }
        val stroke = Stroke(width = radius * 0.09f, cap = StrokeCap.Round)
        val brush = skyBrush
        ops += { clipPath(clip) { strokes.forEach { drawPath(it, brush, style = stroke) } } }
    }

    private fun wavePath(y: Float, left: Float, right: Float, amplitude: Float, waves: Float, phase: Float) = Path().apply {
        val steps = 24
        for (step in 0..steps) {
            val t = step / steps.toFloat()
            val x = left + (right - left) * t
            val dy = amplitude * sin(2 * PI * (waves * t + phase)).toFloat()
            if (step == 0) moveTo(x, y + dy) else lineTo(x, y + dy)
        }
    }

    private fun ridge(ridge: Ridge) {
        val random = Seeded(cover.seed * 17 + (ridge.top * 1000).toInt())
        val path = if (ridge.shape == RidgeShape.CLOUDS) cloudEdge(ridge, random) else edge(ridge)
        // Trees and buildings go in their own path: added shapes wind the other way and would cut holes.
        val extras = Path()
        val lights = mutableListOf<Rect>()
        when (ridge.shape) {
            RidgeShape.PINES -> {
                val count = (ridge.waves * 5).toInt().coerceAtLeast(4)
                repeat(count) { index ->
                    val x = (index + random.next() * 0.8f) / count
                    val height = ridge.amplitude * (2.2f + random.next() * 1.6f) * h
                    extras.addPine(x * w, ridge.yAt(x) * h + height * 0.08f, height)
                }
            }
            RidgeShape.SKYLINE -> {
                var x = -random.next() * 0.05f
                while (x < 1f) {
                    val width = 0.07f + random.next() * 0.08f
                    val height = ridge.amplitude * (0.5f + random.next() * 1.8f)
                    val building = Rect(x * w, (ridge.top - height) * h, (x + width) * w, ridge.top * h + 1f)
                    extras.addRect(building)
                    if (ridge.lights != null) lights += windowLights(building, random)
                    x += width + random.next() * 0.015f
                }
            }
            else -> Unit
        }
        val top = (ridge.top - ridge.amplitude * 3) * h
        val brush = Brush.verticalGradient(listOf(ridge.color, lerp(ridge.color, Color.Black, 0.18f)), startY = top, endY = h)
        val lightColor = ridge.lights
        ops += {
            drawPath(extras, brush)
            drawPath(path, brush)
            if (lightColor != null) lights.forEach { drawRect(lightColor, it.topLeft, it.size) }
        }
    }

    private fun edge(ridge: Ridge) = Path().apply {
        val steps = 32
        moveTo(0f, h)
        for (step in 0..steps) {
            val t = step / steps.toFloat()
            lineTo(t * w, ridge.yAt(t) * h)
        }
        lineTo(w, h)
        close()
    }

    /** A scalloped edge of soft bumps, like the top of a bank of clouds. */
    private fun cloudEdge(ridge: Ridge, random: Seeded) = Path().apply {
        val y = ridge.top * h
        moveTo(0f, h)
        lineTo(0f, y)
        var x = -random.next() * w * 0.08f
        while (x < w) {
            val width = w / (ridge.waves * 3f) * (0.7f + random.next() * 0.7f)
            val rise = ridge.amplitude * h * (0.9f + random.next() * 0.9f)
            arcTo(Rect(x, y - rise, x + width, y + rise), 180f, 180f, false)
            x += width
        }
        lineTo(w, y)
        lineTo(w, h)
        close()
    }

    private fun windowLights(building: Rect, random: Seeded): List<Rect> {
        val cell = u * 0.028f
        val lit = mutableListOf<Rect>()
        var y = building.top + cell
        while (y < building.top + (h - building.top) * 0.6f && y < h) {
            var x = building.left + cell * 0.7f
            while (x + cell * 0.6f < building.right - cell * 0.5f) {
                if (random.next() < 0.28f) lit += Rect(x, y, x + cell * 0.55f, y + cell * 0.6f)
                x += cell
            }
            y += cell * 1.2f
        }
        return lit
    }

    private fun Path.addPine(x: Float, baseY: Float, height: Float) {
        val width = height * 0.42f
        moveTo(x, baseY - height)
        lineTo(x + width * 0.36f, baseY - height * 0.5f)
        lineTo(x + width * 0.22f, baseY - height * 0.5f)
        lineTo(x + width * 0.5f, baseY)
        lineTo(x - width * 0.5f, baseY)
        lineTo(x - width * 0.22f, baseY - height * 0.5f)
        lineTo(x - width * 0.36f, baseY - height * 0.5f)
        close()
    }

    private fun weather() {
        val random = Seeded(cover.seed * 13 + 3)
        when (cover.weather) {
            Weather.NONE, Weather.DROPS -> Unit
            Weather.RAIN, Weather.DRIZZLE -> {
                val heavy = cover.weather == Weather.RAIN
                val count = if (heavy) 46 else 24
                val streaks = List(count) {
                    val x = random.next() * (w + h * 0.2f)
                    val y = random.next() * h
                    val length = u * (if (heavy) 0.07f else 0.045f) * (0.6f + random.next() * 0.6f)
                    Offset(x, y) to Offset(x - length * 0.22f, y + length)
                }
                val alpha = if (heavy) 0.32f else 0.24f
                ops += { streaks.forEach { (start, end) -> drawLine(Light.Pale, start, end, u * 0.006f, StrokeCap.Round, alpha = alpha) } }
            }
            Weather.SNOW -> {
                val flakes = List(38) { Triple(Offset(random.next() * w, random.next() * h), u * (0.006f + random.next() * 0.01f), 0.45f + random.next() * 0.45f) }
                ops += { flakes.forEach { (center, radius, alpha) -> drawCircle(Color.White, radius, center, alpha) } }
            }
        }
    }

    // Window: the room's wall around a pane, a sill and the glazing bars.

    private fun paneRect() = Rect(w * 0.13f, h * 0.08f, w * 0.87f, h * SILL_Y)

    private fun window(window: Window) {
        val pane = paneRect()
        val radius = u * 0.04f
        val hole = Path().apply {
            if (window.arched) {
                val archRadius = pane.width / 2
                moveTo(pane.left, pane.bottom)
                lineTo(pane.left, pane.top + archRadius)
                arcTo(Rect(pane.left, pane.top, pane.right, pane.top + pane.width), 180f, 180f, false)
                lineTo(pane.right, pane.bottom)
                close()
            } else {
                addRoundRect(RoundRect(pane, CornerRadius(radius)))
            }
        }
        if (cover.weather == Weather.DROPS) drops(hole, pane)
        val wall = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, w, h))
            addPath(hole)
        }
        val wallBrush = Brush.verticalGradient(listOf(lerp(window.frame, Color.White, 0.06f), window.frame), startY = 0f, endY = h)
        val bar = u * 0.022f
        val glazing = listOf(
            Rect(pane.center.x - bar / 2, pane.top, pane.center.x + bar / 2, pane.bottom),
            Rect(pane.left, pane.top + pane.height * 0.46f - bar / 2, pane.right, pane.top + pane.height * 0.46f + bar / 2),
        )
        val sill = Rect(pane.left - u * 0.05f, pane.bottom, pane.right + u * 0.05f, pane.bottom + u * 0.03f)
        val sillColor = lerp(window.frame, Light.Peach, 0.18f)
        ops += {
            drawPath(wall, wallBrush)
            clipPath(hole) { glazing.forEach { drawRect(window.frame, it.topLeft, it.size) } }
            drawRect(sillColor, sill.topLeft, sill.size)
        }
    }

    /** Raindrops on the glass, some with a short trail. */
    private fun drops(hole: Path, pane: Rect) {
        val random = Seeded(cover.seed * 5 + 1)
        val drops = List(26) {
            Triple(
                Offset(pane.left + random.next() * pane.width, pane.top + random.next() * pane.height),
                u * (0.008f + random.next() * 0.012f),
                random.next() < 0.35f,
            )
        }
        ops += {
            clipPath(hole) {
                drops.forEach { (center, radius, trail) ->
                    if (trail) drawLine(Light.Pale, center - Offset(0f, radius * 5), center, radius * 0.6f, StrokeCap.Round, alpha = 0.18f)
                    drawCircle(Light.Pale, radius, center, alpha = 0.32f)
                    drawCircle(Color.White, radius * 0.35f, center - Offset(radius * 0.3f, radius * 0.3f), alpha = 0.5f)
                }
            }
        }
    }

    // Props.

    private fun props(on: Int) {
        cover.props.filter { it.on == on }.forEach { prop ->
            val base = when (on) {
                Prop.FREE -> Offset(prop.x * w, prop.y * h)
                Prop.ON_SILL -> Offset(prop.x * w, h * SILL_Y)
                // A prop on a ridge can still be placed at its own height (the piano's keys).
                else -> Offset(prop.x * w, if (prop.y > 0f) prop.y * h else cover.ridges[on].yAt(prop.x) * h + u * 0.008f)
            }
            val ground = if (on in cover.ridges.indices) cover.ridges[on].color else cover.window?.frame ?: cover.ridges.last().color
            ops += Props.build(prop, base, prop.size * u, ground, size, Seeded(cover.seed * 7 + prop.kind.ordinal))
        }
    }

    companion object {
        /** The bottom of a window's pane, where sill props stand. */
        const val SILL_Y = 0.66f
    }
}

/** The edge of [this] ridge at x (both fractions). */
internal fun Ridge.yAt(x: Float): Float {
    val angle = 2 * PI * (waves * x + phase)
    return when (shape) {
        RidgeShape.WAVES -> top + amplitude * sin(angle).toFloat()
        RidgeShape.HILLS, RidgeShape.PINES ->
            top + amplitude * (0.65f * sin(angle).toFloat() + 0.35f * sin(angle * 2.7 + phase * 1.3 + 0.2).toFloat())
        RidgeShape.CLOUDS, RidgeShape.SKYLINE, RidgeShape.FLAT -> top
    }
}

/** A small, stable pseudo-random sequence, so a cover looks the same every time. */
internal class Seeded(seed: Int) {
    private var state = seed.toLong() * 6364136223846793005L + 1442695040888963407L

    /** The next value in 0..1. */
    fun next(): Float {
        state = state * 6364136223846793005L + 1442695040888963407L
        return ((state ushr 33) and 0xFFFFFF).toFloat() / 0xFFFFFF
    }
}
