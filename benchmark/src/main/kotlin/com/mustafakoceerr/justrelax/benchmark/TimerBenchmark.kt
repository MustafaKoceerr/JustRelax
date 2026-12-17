package com.mustafakoceerr.justrelax.benchmark

import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Frame times on the sleep timer in the scene panel: opening it, and the countdown while it runs. */
@RunWith(AndroidJUnit4::class)
class TimerBenchmark {

    @get:Rule
    val rule = MacrobenchmarkRule()

    /** Opening the panel at the timer card, then the card's setup chips. */
    @Test
    fun openTimerCard() = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.WARM,
        iterations = 5,
        setupBlock = {
            startApp()
            playFirstScene()
        },
    ) {
        openTimerSetup()
        device.pressBack()
        device.waitForIdle()
    }

    @Test
    fun runningCountdown() = rule.measureRepeated(
        packageName = PACKAGE_NAME,
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(),
        startupMode = StartupMode.WARM,
        iterations = 5,
        setupBlock = {
            startApp()
            openTimerSetup()
            startTimerFromCard()
        },
    ) {
        Thread.sleep(COUNTDOWN_MS)
        cancelTimerFromCard()
    }

    private companion object {
        const val COUNTDOWN_MS = 5_000L
    }
}
