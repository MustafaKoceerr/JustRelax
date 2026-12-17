package com.mustafakoceerr.justrelax.benchmark

import android.graphics.Point
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

/** The benchmark builds' application id (androidApp adds `.benchmark`), so they install beside the Play app. */
const val PACKAGE_NAME = "com.mustafakoceerr.justrelax.benchmark"

/** A copy of core:presentation's TestTags; the benchmark module does not depend on app code. */
object Tags {
    const val ONBOARDING_SKIP = "onboarding_skip"
    const val SOUND_GRID = "sound_grid"
    const val SOUND_CARD = "sound_card"
    const val VOLUME_SLIDER = "volume_slider"
    const val MINI_PLAYER_TIMER = "mini_player_timer"
    const val SCENE_SLEEP_TIMER = "scene_sleep_timer"

    /** Every ready-made scene's card on the Scenes tab (`home_preset_<id>`). */
    val ANY_PRESET: Pattern = Pattern.compile("home_preset_.*")
    fun tab(name: String) = "tab_$name"
}

private const val TIMEOUT_MS = 10_000L

fun MacrobenchmarkScope.waitFor(tag: String, timeoutMs: Long = TIMEOUT_MS): UiObject2 =
    device.wait(Until.findObject(By.res(tag)), timeoutMs)
        ?: error("No view with test tag '$tag' after $timeoutMs ms")

fun MacrobenchmarkScope.findOrNull(tag: String): UiObject2? = device.findObject(By.res(tag))

/** Starts the app and waits for the Scenes tab, which is where it opens; the consent card, if any, sits below the scenes. */
fun MacrobenchmarkScope.startApp() {
    pressHome()
    startActivityAndWait()
    waitForMain()
}

fun MacrobenchmarkScope.waitForMain() {
    val home = By.res(Tags.tab("home"))
    // A fresh install opens on the introduction.
    device.wait(Until.hasObject(By.res(Pattern.compile("${Tags.ONBOARDING_SKIP}|${Tags.tab("home")}"))), TIMEOUT_MS)
    if (!device.hasObject(home)) findOrNull(Tags.ONBOARDING_SKIP)?.click()
    waitFor(Tags.tab("home"))
}

fun MacrobenchmarkScope.openTab(name: String) {
    waitFor(Tags.tab(name)).click()
    device.waitForIdle()
}

/** Taps the first scene card on the Scenes tab, so a scene plays and the mini player shows. */
fun MacrobenchmarkScope.playFirstScene() {
    openTab("home")
    device.wait(Until.findObject(By.res(Tags.ANY_PRESET)), TIMEOUT_MS)?.click()
        ?: error("No scene card on the Scenes tab after $TIMEOUT_MS ms")
    waitFor(Tags.MINI_PLAYER_TIMER)
}

/**
 * The sleep timer card of the scene panel, in setup mode: a scene is started if nothing plays, the
 * mini player's Sleep button opens the panel at the card, and a timer left running by an earlier run is cancelled.
 */
fun MacrobenchmarkScope.openTimerSetup(): UiObject2 {
    if (findOrNull(Tags.MINI_PLAYER_TIMER) == null) playFirstScene()
    waitFor(Tags.MINI_PLAYER_TIMER).click()
    val card = waitFor(Tags.SCENE_SLEEP_TIMER)
    // Running, the card has "+15 min" and cancel; setup has only the length chips.
    if (card.findObjects(By.clickable(true)).size == RUNNING_BUTTONS) {
        card.findObjects(By.clickable(true)).last().click()
        device.waitForIdle()
    }
    return waitFor(Tags.SCENE_SLEEP_TIMER)
}

/** The first of the card's length chips starts its timer; the card then has two buttons, "+15 min" and cancel. */
fun MacrobenchmarkScope.startTimerFromCard() {
    waitFor(Tags.SCENE_SLEEP_TIMER).findObject(By.clickable(true)).click()
    device.wait(Until.findObject(By.res(Tags.SCENE_SLEEP_TIMER)), TIMEOUT_MS)
    device.waitForIdle()
}

fun MacrobenchmarkScope.cancelTimerFromCard() {
    waitFor(Tags.SCENE_SLEEP_TIMER).findObjects(By.clickable(true)).last().click()
    device.waitForIdle()
}

private const val RUNNING_BUTTONS = 2

/**
 * Flicks [view] up and then down inside its own bounds. UiObject2.fling did not reach the timer's
 * wheel on a real phone (no frames were drawn), so the swipe is spelled out.
 */
fun MacrobenchmarkScope.flingTwice(view: UiObject2) {
    flick(view, up = true)
    flick(view, up = false)
}

/** One fast swipe up (to later numbers) or down inside [view]. */
fun MacrobenchmarkScope.flick(view: UiObject2, up: Boolean) {
    val bounds = view.visibleBounds
    val x = bounds.centerX()
    val low = bounds.top + bounds.height() * 3 / 4
    val high = bounds.top + bounds.height() / 4
    if (up) device.swipe(x, low, x, high, FLICK_STEPS) else device.swipe(x, high, x, low, FLICK_STEPS)
    device.waitForIdle()
}

/** About 5 ms per step: a 80 ms swipe, fast enough to fling and with enough points to measure its speed. */
private const val FLICK_STEPS = 16

/** Scrolls the Sounds tab's list down and back up; with a few dozen sounds it has plenty to scroll. */
fun MacrobenchmarkScope.scrollSounds() {
    flingTwice(waitFor(Tags.SOUND_GRID))
}

/** Drags across [view] (a slider or a playing sound tile) from one end to the other and back. */
fun MacrobenchmarkScope.dragAcross(view: UiObject2) {
    val bounds = view.visibleBounds
    val y = bounds.centerY()
    view.drag(Point(bounds.left + bounds.width() / 10, y), 600)
    view.drag(Point(bounds.right - bounds.width() / 10, y), 600)
    device.waitForIdle()
}
