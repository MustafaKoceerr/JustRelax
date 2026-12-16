package com.mustafakoceerr.justrelax.feature.home.cover

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp

/**
 * The small things that make a cover its scene: a tent, a ship's lantern, a campfire. Each one is
 * built at [base] (where it stands) at size [s] in pixels, in the ground's colour [ground] so it
 * reads as part of the silhouette, with one warm light where the scene has one.
 */
internal object Props {

    fun build(prop: Prop, base: Offset, s: Float, ground: Color, size: Size, random: Seeded): DrawScope.() -> Unit {
        val dark = lerp(ground, Color.Black, 0.25f)
        return when (prop.kind) {
            PropKind.TENT -> tent(base, s, dark)
            PropKind.CABIN -> cabin(base, s, dark)
            PropKind.SHIP -> ship(base, s, dark)
            PropKind.CAR -> car(base, s, dark)
            PropKind.TRAIN -> train(base, s, dark, size)
            PropKind.WING -> wing(base, s, dark, size)
            PropKind.CAMPFIRE -> campfire(base, s, dark)
            PropKind.GULLS -> gulls(base, s, random)
            PropKind.PIANO -> piano(base, s, size)
            PropKind.WATERFALL -> waterfall(base, s, size)
            PropKind.BOWL -> bowl(base, s)
            PropKind.FIREFLIES -> fireflies(base, s, size, random)
            PropKind.STREAM -> stream(base, s, size)
            PropKind.STAR_MOBILE -> starMobile(s, size)
            PropKind.FLOWERS -> flowers(base, s, size, random)
            PropKind.CUP -> cup(base, s)
            PropKind.BOOKS -> books(base, s, size, random)
            PropKind.LAMP -> lamp(base, s, dark)
            PropKind.PLANT -> plant(base, s)
        }
    }

    private fun glow(center: Offset, radius: Float, alpha: Float = 0.5f, color: Color = Light.Peach) = Brush.radialGradient(
        listOf(color.copy(alpha = alpha), color.copy(alpha = alpha * 0.25f), Color.Transparent),
        center = center,
        radius = radius,
    )

    private fun tent(base: Offset, s: Float, dark: Color): DrawScope.() -> Unit {
        val body = Path().apply {
            moveTo(base.x, base.y - s * 0.62f)
            lineTo(base.x + s * 0.55f, base.y)
            lineTo(base.x - s * 0.55f, base.y)
            close()
        }
        val door = Path().apply {
            moveTo(base.x, base.y - s * 0.36f)
            lineTo(base.x + s * 0.16f, base.y)
            lineTo(base.x - s * 0.16f, base.y)
            close()
        }
        val light = glow(Offset(base.x, base.y - s * 0.15f), s * 0.9f, 0.45f)
        val lit = Brush.verticalGradient(listOf(Light.Pale, Light.Ember), startY = base.y - s * 0.36f, endY = base.y)
        return {
            drawCircle(light, s * 0.9f, Offset(base.x, base.y - s * 0.15f))
            drawPath(body, dark)
            drawPath(door, lit)
        }
    }

    private fun cabin(base: Offset, s: Float, dark: Color): DrawScope.() -> Unit {
        val wall = Rect(base.x - s * 0.42f, base.y - s * 0.42f, base.x + s * 0.42f, base.y)
        val roof = Path().apply {
            moveTo(base.x - s * 0.55f, wall.top + s * 0.02f)
            lineTo(base.x, base.y - s * 0.78f)
            lineTo(base.x + s * 0.55f, wall.top + s * 0.02f)
            close()
        }
        val snow = Path().apply {
            moveTo(base.x - s * 0.55f, wall.top + s * 0.02f)
            lineTo(base.x, base.y - s * 0.78f)
            lineTo(base.x + s * 0.55f, wall.top + s * 0.02f)
            lineTo(base.x + s * 0.44f, wall.top + s * 0.0f)
            lineTo(base.x, base.y - s * 0.68f)
            lineTo(base.x - s * 0.44f, wall.top + s * 0.0f)
            close()
        }
        val chimney = Rect(base.x + s * 0.2f, base.y - s * 0.78f, base.x + s * 0.32f, base.y - s * 0.5f)
        val pane = Rect(base.x - s * 0.2f, base.y - s * 0.3f, base.x + s * 0.02f, base.y - s * 0.1f)
        val light = glow(pane.center, s * 0.8f, 0.5f)
        return {
            drawCircle(light, s * 0.8f, pane.center)
            drawRect(dark, chimney.topLeft, chimney.size)
            drawRect(dark, wall.topLeft, wall.size)
            drawPath(roof, dark)
            drawPath(snow, Color.White, alpha = 0.85f)
            drawRect(Light.Peach, pane.topLeft, pane.size)
        }
    }

    private fun ship(base: Offset, s: Float, dark: Color): DrawScope.() -> Unit {
        val hull = Path().apply {
            moveTo(base.x - s * 0.6f, base.y - s * 0.16f)
            lineTo(base.x + s * 0.62f, base.y - s * 0.2f)
            lineTo(base.x + s * 0.45f, base.y + s * 0.04f)
            lineTo(base.x - s * 0.48f, base.y + s * 0.04f)
            close()
        }
        val cabin = Rect(base.x - s * 0.3f, base.y - s * 0.34f, base.x + s * 0.12f, base.y - s * 0.16f)
        val mast = Rect(base.x - s * 0.02f, base.y - s * 0.78f, base.x + s * 0.02f, base.y - s * 0.3f)
        val lantern = Offset(base.x + s * 0.02f, base.y - s * 0.8f)
        val portholes = List(3) { Offset(base.x - s * 0.22f + it * s * 0.13f, base.y - s * 0.25f) }
        val light = glow(lantern, s * 0.55f, 0.6f)
        return {
            drawPath(hull, dark)
            drawRect(dark, cabin.topLeft, cabin.size)
            drawRect(dark, mast.topLeft, mast.size)
            portholes.forEach { drawCircle(Light.Peach, s * 0.03f, it, alpha = 0.9f) }
            drawCircle(light, s * 0.55f, lantern)
            drawCircle(Light.Pale, s * 0.045f, lantern)
        }
    }

    private fun car(base: Offset, s: Float, dark: Color): DrawScope.() -> Unit {
        val body = Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(Rect(base.x - s * 0.5f, base.y - s * 0.28f, base.x + s * 0.5f, base.y - s * 0.04f), CornerRadius(s * 0.08f)))
            moveTo(base.x - s * 0.3f, base.y - s * 0.26f)
            lineTo(base.x - s * 0.18f, base.y - s * 0.48f)
            lineTo(base.x + s * 0.2f, base.y - s * 0.48f)
            lineTo(base.x + s * 0.34f, base.y - s * 0.26f)
            close()
        }
        val tail = listOf(Offset(base.x - s * 0.44f, base.y - s * 0.18f), Offset(base.x + s * 0.44f, base.y - s * 0.18f))
        val red = Color(0xFFFF6A4D)
        val glows = tail.map { glow(it, s * 0.4f, 0.55f, red) }
        val road = List(4) { index -> Offset(base.x - s * 1.6f + index * s * 1.1f, base.y + s * 0.18f) }
        return {
            road.forEach { drawLine(Light.Peach, it, it + Offset(s * 0.45f, 0f), s * 0.03f, StrokeCap.Round, alpha = 0.35f) }
            drawCircle(dark, s * 0.1f, Offset(base.x - s * 0.3f, base.y - s * 0.03f))
            drawCircle(dark, s * 0.1f, Offset(base.x + s * 0.3f, base.y - s * 0.03f))
            drawPath(body, dark)
            tail.forEachIndexed { index, light ->
                drawCircle(glows[index], s * 0.4f, light)
                drawCircle(red, s * 0.045f, light)
            }
        }
    }

    private fun train(base: Offset, s: Float, dark: Color, size: Size): DrawScope.() -> Unit {
        val height = s * 0.32f
        val left = size.width * 0.06f
        val right = size.width * 0.98f
        val cars = 3
        val gap = s * 0.04f
        val carWidth = (right - left - gap * (cars - 1)) / cars
        val bodies = List(cars) { Rect(left + it * (carWidth + gap), base.y - height, left + it * (carWidth + gap) + carWidth, base.y) }
        val windows = bodies.flatMap { car ->
            val count = 4
            val paneWidth = car.width / (count * 1.6f)
            List(count) { index ->
                val x = car.left + paneWidth * 0.5f + index * car.width / count
                Rect(x, car.top + height * 0.22f, x + paneWidth, car.top + height * 0.56f)
            }
        }
        val rail = Rect(0f, base.y, size.width, base.y + s * 0.03f)
        return {
            drawRect(dark, rail.topLeft, rail.size)
            bodies.forEach { drawRoundRect(dark, it.topLeft, it.size, CornerRadius(s * 0.06f)) }
            windows.forEach { drawRoundRect(Light.Apricot, it.topLeft, it.size, CornerRadius(s * 0.015f), alpha = 0.92f) }
        }
    }

    private fun wing(base: Offset, s: Float, dark: Color, size: Size): DrawScope.() -> Unit {
        val wing = Path().apply {
            moveTo(size.width + s * 0.1f, base.y - s * 0.12f)
            lineTo(base.x, base.y + s * 0.02f)
            lineTo(base.x + s * 0.08f, base.y + s * 0.1f)
            lineTo(size.width + s * 0.1f, base.y + s * 0.28f)
            close()
        }
        val tip = Offset(base.x + s * 0.02f, base.y + s * 0.04f)
        val light = glow(tip, s * 0.35f, 0.7f, Color(0xFFFF6A4D))
        return {
            drawPath(wing, dark)
            drawCircle(light, s * 0.35f, tip)
            drawCircle(Color(0xFFFF8A6D), s * 0.03f, tip)
        }
    }

    private fun campfire(base: Offset, s: Float, dark: Color): DrawScope.() -> Unit {
        val center = Offset(base.x, base.y - s * 0.2f)
        val light = glow(center, s * 1.4f, 0.55f, Light.Ember)
        val flames = listOf(
            Triple(Light.Flame, 0.5f, 0.32f),
            Triple(Light.Ember, 0.38f, 0.24f),
            Triple(Light.Pale, 0.22f, 0.13f),
        ).map { (color, height, width) ->
            color to Path().apply {
                moveTo(base.x, base.y - s * height - s * 0.06f)
                cubicTo(base.x + s * width, base.y - s * height * 0.45f, base.x + s * width * 0.7f, base.y - s * 0.04f, base.x, base.y - s * 0.04f)
                cubicTo(base.x - s * width * 0.7f, base.y - s * 0.04f, base.x - s * width, base.y - s * height * 0.45f, base.x, base.y - s * height - s * 0.06f)
                close()
            }
        }
        return {
            drawCircle(light, s * 1.4f, center)
            drawLine(dark, base + Offset(-s * 0.34f, 0f), base + Offset(s * 0.3f, -s * 0.1f), s * 0.09f, StrokeCap.Round)
            drawLine(dark, base + Offset(s * 0.34f, 0f), base + Offset(-s * 0.3f, -s * 0.1f), s * 0.09f, StrokeCap.Round)
            flames.forEach { (color, path) -> drawPath(path, color) }
        }
    }

    private fun gulls(base: Offset, s: Float, random: Seeded): DrawScope.() -> Unit {
        val birds = List(3) { index ->
            Offset(base.x + (index - 1) * s * 0.5f + random.next() * s * 0.2f, base.y + random.next() * s * 0.35f) to s * (0.13f + random.next() * 0.07f)
        }
        val paths = birds.map { (center, span) ->
            Path().apply {
                moveTo(center.x - span, center.y - span * 0.3f)
                quadraticTo(center.x - span * 0.45f, center.y - span * 0.55f, center.x, center.y)
                quadraticTo(center.x + span * 0.45f, center.y - span * 0.55f, center.x + span, center.y - span * 0.3f)
            }
        }
        val stroke = Stroke(width = s * 0.03f, cap = StrokeCap.Round)
        return { paths.forEach { drawPath(it, Color(0xFF5B4A4A), alpha = 0.75f, style = stroke) } }
    }

    private fun piano(base: Offset, s: Float, size: Size): DrawScope.() -> Unit {
        val keysTop = base.y
        val keysBottom = base.y + s * 0.3f
        val whiteCount = 11
        val keyWidth = size.width / whiteCount
        val whites = List(whiteCount) { Rect(it * keyWidth + keyWidth * 0.04f, keysTop, (it + 1) * keyWidth - keyWidth * 0.04f, keysBottom) }
        // Black keys after the 1st, 2nd, 4th, 5th and 6th white key of each octave.
        val blacks = (0 until whiteCount - 1).filter { it % 7 in setOf(0, 1, 3, 4, 5) }.map {
            val x = (it + 1) * keyWidth
            Rect(x - keyWidth * 0.3f, keysTop, x + keyWidth * 0.3f, keysTop + (keysBottom - keysTop) * 0.6f)
        }
        val ivory = Brush.verticalGradient(listOf(Color(0xFFF7EEE4), Color(0xFFD9CABB)), startY = keysTop, endY = keysBottom)
        val fall = Rect(0f, keysTop - s * 0.06f, size.width, keysTop)
        return {
            drawRect(Color(0xFF15110F), fall.topLeft, fall.size)
            whites.forEach { drawRect(ivory, it.topLeft, it.size) }
            blacks.forEach { drawRoundRect(Color(0xFF15110F), it.topLeft, it.size, CornerRadius(keyWidth * 0.08f)) }
        }
    }

    private fun waterfall(base: Offset, s: Float, size: Size): DrawScope.() -> Unit {
        val top = base.y
        val bottom = size.height * 0.66f
        val cliff = Color(0xFF55705F)
        val leftRock = Path().apply {
            moveTo(0f, top - s * 0.1f)
            lineTo(base.x - s * 0.3f, top)
            lineTo(base.x - s * 0.24f, bottom)
            lineTo(0f, bottom)
            close()
        }
        val rightRock = Path().apply {
            moveTo(size.width, top - s * 0.18f)
            lineTo(base.x + s * 0.3f, top)
            lineTo(base.x + s * 0.24f, bottom)
            lineTo(size.width, bottom)
            close()
        }
        val water = Path().apply {
            moveTo(base.x - s * 0.3f, top)
            lineTo(base.x + s * 0.3f, top)
            lineTo(base.x + s * 0.24f, bottom)
            lineTo(base.x - s * 0.24f, bottom)
            close()
        }
        val waterBrush = Brush.verticalGradient(listOf(Color(0xFFE8F3F2), Color(0xFFB4D6DA)), startY = top, endY = bottom)
        val streaks = List(5) { index -> base.x - s * 0.2f + index * s * 0.1f }
        val mist = glow(Offset(base.x, bottom), s * 0.7f, 0.7f, Color.White)
        return {
            drawPath(leftRock, cliff)
            drawPath(rightRock, lerp(cliff, Color.Black, 0.12f))
            drawPath(water, waterBrush)
            streaks.forEach { drawLine(Color.White, Offset(it, top + s * 0.05f), Offset(it, bottom - s * 0.05f), s * 0.015f, alpha = 0.55f) }
            drawCircle(mist, s * 0.7f, Offset(base.x, bottom))
        }
    }

    private fun bowl(base: Offset, s: Float): DrawScope.() -> Unit {
        val bowl = Path().apply {
            moveTo(base.x - s * 0.5f, base.y - s * 0.34f)
            cubicTo(base.x - s * 0.46f, base.y + s * 0.02f, base.x + s * 0.46f, base.y + s * 0.02f, base.x + s * 0.5f, base.y - s * 0.34f)
            close()
        }
        val rim = Rect(base.x - s * 0.5f, base.y - s * 0.4f, base.x + s * 0.5f, base.y - s * 0.28f)
        val metal = Brush.horizontalGradient(listOf(Light.Rust, Light.Apricot, Light.Rust), startX = base.x - s * 0.5f, endX = base.x + s * 0.5f)
        val rings = listOf(0.75f, 1.05f, 1.35f)
        val stroke = Stroke(width = s * 0.025f)
        return {
            rings.forEachIndexed { index, scale ->
                drawArc(
                    Light.Pale, 200f, 140f, false,
                    topLeft = Offset(base.x - s * scale, base.y - s * 0.34f - s * scale * 0.55f),
                    size = Size(s * scale * 2, s * scale * 1.1f),
                    alpha = 0.45f - index * 0.12f,
                    style = stroke,
                )
            }
            drawPath(bowl, metal)
            drawOval(Color(0xFF6B3A17), rim.topLeft, rim.size)
            drawOval(Light.Apricot, rim.topLeft, rim.size, style = Stroke(s * 0.025f))
        }
    }

    private fun fireflies(base: Offset, s: Float, size: Size, random: Seeded): DrawScope.() -> Unit {
        val flies = List(7) { Offset(random.next() * size.width, base.y - random.next() * s) }
        val glows = flies.map { glow(it, s * 0.09f, 0.8f, Color(0xFFFFE9A8)) }
        return {
            flies.forEachIndexed { index, center ->
                drawCircle(glows[index], s * 0.09f, center)
                drawCircle(Color(0xFFFFF4C9), s * 0.012f, center)
            }
        }
    }

    /** A stream that widens from the horizon towards the viewer, with a few glints. */
    private fun stream(base: Offset, s: Float, size: Size): DrawScope.() -> Unit {
        val far = base.y
        val near = size.height
        val path = Path().apply {
            moveTo(base.x - s * 0.04f, far)
            cubicTo(base.x - s * 0.5f, far + (near - far) * 0.35f, base.x + s * 0.6f, far + (near - far) * 0.6f, base.x - s * 0.7f, near)
            lineTo(base.x + s * 0.2f, near)
            cubicTo(base.x + s * 1.0f, far + (near - far) * 0.6f, base.x - s * 0.05f, far + (near - far) * 0.35f, base.x + s * 0.04f, far)
            close()
        }
        val water = Brush.verticalGradient(listOf(Light.Pale.copy(alpha = 0.75f), Color(0xFF8FB0B8).copy(alpha = 0.55f)), startY = far, endY = near)
        val glints = List(4) { index ->
            val t = 0.15f + index * 0.2f
            Offset(base.x + s * (0.05f - index * 0.04f), far + (near - far) * t)
        }
        return {
            drawPath(path, water)
            glints.forEachIndexed { index, glint ->
                val length = s * (0.06f + index * 0.04f)
                drawLine(Color.White, glint - Offset(length, 0f), glint + Offset(length, 0f), s * 0.012f, StrokeCap.Round, alpha = 0.6f)
            }
        }
    }

    /** A baby's mobile: three little stars hanging from the top edge. */
    private fun starMobile(s: Float, size: Size): DrawScope.() -> Unit {
        val strings = listOf(0.22f to 0.2f, 0.4f to 0.32f, 0.56f to 0.16f).map { (x, length) ->
            Offset(size.width * x, 0f) to Offset(size.width * x, size.height * length)
        }
        val stars = strings.map { (_, end) -> star(end + Offset(0f, s * 0.06f), s * 0.07f) }
        return {
            strings.forEach { (start, end) -> drawLine(Light.Pale, start, end, s * 0.008f, alpha = 0.5f) }
            stars.forEach { drawPath(it, Light.Peach) }
        }
    }

    private fun star(center: Offset, radius: Float) = Path().apply {
        for (point in 0 until 8) {
            val angle = Math.PI / 4 * point - Math.PI / 2
            val r = if (point % 2 == 0) radius else radius * 0.42f
            val x = center.x + (r * Math.cos(angle)).toFloat()
            val y = center.y + (r * Math.sin(angle)).toFloat()
            if (point == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }

    private fun flowers(base: Offset, s: Float, size: Size, random: Seeded): DrawScope.() -> Unit {
        val colors = listOf(Color(0xFFFFF1D6), Light.Peach, Color(0xFFF4B7A6))
        val blooms = List(16) { Triple(Offset(random.next() * size.width, base.y + random.next() * s * 0.35f), s * (0.018f + random.next() * 0.016f), colors[it % colors.size]) }
        return { blooms.forEach { (center, radius, color) -> drawCircle(color, radius, center, alpha = 0.9f) } }
    }

    private fun cup(base: Offset, s: Float): DrawScope.() -> Unit {
        val cup = Path().apply {
            moveTo(base.x - s * 0.26f, base.y - s * 0.42f)
            lineTo(base.x + s * 0.26f, base.y - s * 0.42f)
            cubicTo(base.x + s * 0.26f, base.y - s * 0.1f, base.x + s * 0.16f, base.y, base.x, base.y)
            cubicTo(base.x - s * 0.16f, base.y, base.x - s * 0.26f, base.y - s * 0.1f, base.x - s * 0.26f, base.y - s * 0.42f)
            close()
        }
        val ceramic = Color(0xFFEBD9C6)
        val steam = List(2) { index ->
            val x = base.x - s * 0.08f + index * s * 0.16f
            Path().apply {
                moveTo(x, base.y - s * 0.5f)
                cubicTo(x - s * 0.1f, base.y - s * 0.62f, x + s * 0.1f, base.y - s * 0.72f, x, base.y - s * 0.86f)
            }
        }
        val stroke = Stroke(width = s * 0.035f, cap = StrokeCap.Round)
        return {
            steam.forEach { drawPath(it, Color.White, alpha = 0.4f, style = stroke) }
            drawArc(ceramic, -90f, 180f, false, Offset(base.x + s * 0.16f, base.y - s * 0.36f), Size(s * 0.22f, s * 0.22f), style = Stroke(s * 0.05f))
            drawPath(cup, ceramic)
        }
    }

    private fun books(base: Offset, s: Float, size: Size, random: Seeded): DrawScope.() -> Unit {
        val colors = listOf(Color(0xFF7A3E2B), Color(0xFF3F4F5A), Color(0xFF8C6A3A), Color(0xFF5B3550), Color(0xFF2F4A3C))
        val spines = mutableListOf<Pair<Rect, Color>>()
        var x = base.x
        var index = 0
        while (x < base.x + s * 1.6f && x < size.width * 0.86f) {
            val width = s * (0.1f + random.next() * 0.06f)
            val height = s * (0.42f + random.next() * 0.22f)
            spines += Rect(x, base.y - height, x + width, base.y) to colors[index % colors.size]
            x += width + s * 0.012f
            index++
        }
        return { spines.forEach { (rect, color) -> drawRect(color, rect.topLeft, rect.size) } }
    }

    private fun lamp(base: Offset, s: Float, dark: Color): DrawScope.() -> Unit {
        val joint = Offset(base.x + s * 0.18f, base.y - s * 0.5f)
        val head = Offset(base.x - s * 0.14f, base.y - s * 0.78f)
        val shade = Path().apply {
            moveTo(head.x - s * 0.06f, head.y - s * 0.1f)
            lineTo(head.x + s * 0.1f, head.y - s * 0.02f)
            lineTo(head.x - s * 0.04f, head.y + s * 0.22f)
            lineTo(head.x - s * 0.3f, head.y + s * 0.08f)
            close()
        }
        val bulb = Offset(head.x - s * 0.15f, head.y + s * 0.16f)
        val light = glow(bulb, s * 1.1f, 0.55f)
        return {
            drawCircle(light, s * 1.1f, bulb)
            drawLine(dark, base, joint, s * 0.04f, StrokeCap.Round)
            drawLine(dark, joint, head, s * 0.04f, StrokeCap.Round)
            drawOval(dark, Offset(base.x - s * 0.18f, base.y - s * 0.05f), Size(s * 0.36f, s * 0.08f))
            drawPath(shade, dark)
            drawCircle(Light.Pale, s * 0.05f, bulb)
        }
    }

    private fun plant(base: Offset, s: Float): DrawScope.() -> Unit {
        val pot = Path().apply {
            moveTo(base.x - s * 0.18f, base.y - s * 0.28f)
            lineTo(base.x + s * 0.18f, base.y - s * 0.28f)
            lineTo(base.x + s * 0.13f, base.y)
            lineTo(base.x - s * 0.13f, base.y)
            close()
        }
        val leaf = Color(0xFF4F7A5A)
        val leaves = listOf(-50f, -20f, 10f, 40f, -75f, 65f).map { angle ->
            val radians = Math.toRadians(angle.toDouble() - 90)
            val length = s * 0.42f
            Offset(base.x + (length * Math.cos(radians)).toFloat(), base.y - s * 0.28f + (length * Math.sin(radians)).toFloat())
        }
        val stem = Offset(base.x, base.y - s * 0.28f)
        return {
            leaves.forEach { tip ->
                drawLine(leaf, stem, tip, s * 0.09f, StrokeCap.Round)
            }
            drawPath(pot, Light.Rust)
        }
    }
}
