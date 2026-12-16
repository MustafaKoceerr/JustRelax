package com.mustafakoceerr.justrelax.core.playback

import com.mustafakoceerr.justrelax.core.data.repository.SceneRepository
import com.mustafakoceerr.justrelax.core.data.repository.SoundRepository
import com.mustafakoceerr.justrelax.core.model.Sound
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.playback.soundscape.PlayableLayer
import com.mustafakoceerr.justrelax.core.playback.soundscape.PlayableScene
import com.mustafakoceerr.justrelax.core.playback.soundscape.SoundscapeEngine
import com.mustafakoceerr.justrelax.core.playback.timer.SleepTimer
import com.mustafakoceerr.justrelax.core.playback.timer.TimerState
import com.mustafakoceerr.justrelax.core.playback.timer.TimerStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.time.Duration.Companion.seconds

/**
 * The platform-independent half of the player: it renders the scene from [SceneRepository] on the
 * [engine] and owns play/pause. The platform player (Android: a Media3 SimpleBasePlayer) maps its
 * commands and audio-focus decisions onto [setPlayWhenReady], [setSuppressed] and [setDuckVolume].
 *
 * The engine runs on [engineContext], so on Android a slider drag only posts the new scene to the
 * audio thread instead of running the engine and its players inside the main thread's input handling.
 *
 * Near the end of the sleep timer the scene falls asleep (see [SleepFade]); that only changes what
 * the engine plays, never the scene in the repository.
 */
internal class SoundscapeSession(
    private val sceneRepository: SceneRepository,
    soundRepository: SoundRepository,
    engineFactory: (CoroutineScope) -> SoundscapeEngine,
    private val sleepTimer: SleepTimer,
    context: CoroutineContext,
    engineContext: CoroutineContext = context,
) {
    enum class PlayWhenReadyReason { USER, AUDIO_FOCUS_LOSS, BECOMING_NOISY, SLEEP_TIMER, SCENE_CLEARED }

    data class State(
        val hasContent: Boolean = false,
        val playWhenReady: Boolean = false,
        val reason: PlayWhenReadyReason = PlayWhenReadyReason.USER,
        val isSuppressed: Boolean = false,
    ) {
        val isRunning: Boolean get() = hasContent && playWhenReady && !isSuppressed
    }

    private val scope = CoroutineScope(context + SupervisorJob())
    private val engineScope = CoroutineScope(scope.coroutineContext + engineContext)
    private val engine = engineFactory(engineScope)

    private val _state = MutableStateFlow(State(hasContent = sceneRepository.scene.value.layers.isNotEmpty()))
    val state: StateFlow<State> = _state.asStateFlow()

    private val duckVolume = MutableStateFlow(1f)
    private val fadeVolume = MutableStateFlow(1f)
    private var fadeJob: Job? = null
    private val sleepVolume = MutableStateFlow(1f)
    private val sleepStage = MutableStateFlow(SleepStage.AWAKE)
    private var sleepJob: Job? = null

    private val jobs = listOf(
        engineScope.launch {
            combine(sceneRepository.scene, soundRepository.getSounds(), sleepStage) { scene, sounds, stage ->
                resolve(scene, sounds).fallingAsleep(stage)
            }
                .distinctUntilChanged()
                .conflate() // a slow apply should skip to the latest scene, never cancel half-way
                .collect { engine.apply(it) }
        },
        scope.launch {
            sceneRepository.scene
                .map { it.layers.isNotEmpty() }
                .distinctUntilChanged()
                .drop(1)
                .collect(::onContentChanged)
        },
        engineScope.launch {
            combine(_state.map { it.isRunning }, duckVolume, fadeVolume, sleepVolume) { running, duck, fade, sleep ->
                running to duck * fade * sleep
            }
                .distinctUntilChanged()
                .collect { (running, volume) ->
                    // Never let a volume change be heard right before a pause.
                    if (running) {
                        engine.setMasterVolume(volume)
                        engine.setRunning(true)
                    } else {
                        engine.setRunning(false)
                        engine.setMasterVolume(volume)
                    }
                }
        },
        scope.launch { sleepTimer.expirations.collect { fadeOutAndPause() } },
    )

    init {
        followSleepTimer()
    }

    fun setPlayWhenReady(playWhenReady: Boolean, reason: PlayWhenReadyReason = PlayWhenReadyReason.USER) {
        cancelFade()
        updatePlayWhenReady(playWhenReady, reason)
    }

    /** Paused for a moment by the platform (e.g. a phone call), keeping playWhenReady. */
    fun setSuppressed(suppressed: Boolean) = _state.update { it.copy(isSuppressed = suppressed) }

    fun setDuckVolume(volume: Float) {
        duckVolume.value = volume.coerceIn(0f, 1f)
    }

    /** Stops sound and frees the engine; the scene stays in the repository for the next session. */
    fun release() {
        cancelFade()
        sleepJob?.cancel()
        jobs.forEach { it.cancel() }
        engineScope.launch {
            engine.stop()
            scope.cancel()
        }
    }

    private fun onContentChanged(hasContent: Boolean) {
        _state.update { it.copy(hasContent = hasContent) }
        if (!hasContent) {
            setPlayWhenReady(false, PlayWhenReadyReason.SCENE_CLEARED)
            sleepTimer.cancel()
        }
    }

    /**
     * Fades out whatever the sleep fade left, so after a full sleep fade it pauses almost at once and
     * a timer that ran out without one still gets [FADE_OUT_DURATION].
     */
    private fun fadeOutAndPause() {
        if (!_state.value.playWhenReady) return
        cancelFade()
        sleepJob?.cancel() // hold the level the sleep fade reached; the timer is idle now
        val steps = ceil(FADE_OUT_STEPS * sleepVolume.value).toInt()
        fadeJob = scope.launch {
            repeat(steps) { step ->
                delay(FADE_OUT_DURATION / FADE_OUT_STEPS)
                fadeVolume.value = 1f - (step + 1f) / steps
            }
            updatePlayWhenReady(false, PlayWhenReadyReason.SLEEP_TIMER)
            // Paused now, so the next play starts with the whole scene at full volume.
            fadeVolume.value = 1f
            sleepVolume.value = 1f
            sleepStage.value = SleepStage.AWAKE
            followSleepTimer()
        }
    }

    /** Stops the time-out fade only; the sleep fade keeps following the timer, so a pause and play carries on. */
    private fun cancelFade() {
        val wasFading = fadeJob?.isActive == true
        fadeJob?.cancel()
        fadeJob = null
        fadeVolume.value = 1f
        if (wasFading) followSleepTimer() // glides back from the level it held
    }

    /**
     * Keeps [sleepVolume] and [sleepStage] on [SleepFade] for the timer's state. Between the timer's
     * once-a-second ticks it moves in steps no larger than [MAX_SLEEP_STEP], and only as often as
     * that needs (once a second in a ten-minute window). When the target jumps (the timer is
     * cancelled, restarted or resumed) it glides there over [SLEEP_GLIDE_SECONDS] instead. A paused
     * timer holds the level.
     */
    private fun followSleepTimer() {
        sleepJob?.cancel()
        sleepJob = scope.launch {
            var glide: Glide? = null
            sleepTimer.state.collectLatest { timer ->
                if (timer.status == TimerStatus.PAUSED) return@collectLatest
                val running = timer.status == TimerStatus.RUNNING
                // Never runs ahead of the next tick, which would say where the timer really is.
                fun target(elapsed: Double) =
                    if (running) SleepFade.at(timer.remainingSeconds - elapsed.coerceAtMost(1.0), timer.totalSeconds)
                    else SleepFade.AWAKE

                val current = sleepVolume.value
                if (abs(glide.valueTowards(target(0.0).volume) - current) > MAX_SLEEP_STEP) glide = Glide(from = current)

                val stepsPerSecond = stepsPerSecond(timer, glide != null)
                var step = 0
                while (true) {
                    val elapsed = step.toDouble() / stepsPerSecond
                    val target = target(elapsed)
                    sleepStage.value = target.stage
                    sleepVolume.value = glide.valueTowards(target.volume)
                    if (glide?.isDone == true) glide = null
                    val fading = running && elapsed < 1.0 && target(1.0).volume != target.volume
                    if (glide == null && !fading) break
                    delay(1.seconds / stepsPerSecond)
                    step++
                    glide?.let { it.elapsed += 1.0 / stepsPerSecond }
                }
            }
        }
    }

    private fun stepsPerSecond(timer: TimerState, gliding: Boolean): Int {
        val window = SleepFade.windowSeconds(timer.totalSeconds)
        // (1 - p)² falls fastest at the window's start: 2 / window per second.
        val fadeRate = if (timer.status == TimerStatus.RUNNING && window > 0.0) 2.0 / window else 0.0
        val glideRate = if (gliding) 1.0 / SLEEP_GLIDE_SECONDS else 0.0
        return ceil((fadeRate + glideRate) / MAX_SLEEP_STEP).toInt().coerceIn(1, MAX_SLEEP_STEPS_PER_SECOND)
    }

    /** A move from [from] to a target that may itself still be moving. */
    private class Glide(val from: Float, var elapsed: Double = 0.0) {
        val isDone: Boolean get() = elapsed >= SLEEP_GLIDE_SECONDS
    }

    private fun Glide?.valueTowards(target: Float): Float {
        if (this == null || isDone) return target
        return from + (target - from) * (elapsed / SLEEP_GLIDE_SECONDS).toFloat()
    }

    private fun updatePlayWhenReady(playWhenReady: Boolean, reason: PlayWhenReadyReason) =
        _state.update { it.copy(playWhenReady = playWhenReady, reason = reason) }

    /** Only sounds with every clip on the device play: a bed loops its clip, an event varies between them. */
    private fun resolve(scene: Scene, sounds: List<Sound>): PlayableScene {
        val clipPaths = sounds.filter { it.isDownloaded }.associate { sound -> sound.id to sound.clips.mapNotNull { it.localPath } }
        return PlayableScene(
            scene.layers.mapNotNull { layer ->
                val paths = clipPaths[layer.soundId] ?: return@mapNotNull null
                when (layer) {
                    is Layer.Bed -> PlayableLayer.Bed(layer.soundId, paths.first(), layer.volume)
                    is Layer.Event -> PlayableLayer.Event(layer.soundId, paths, layer.volume, layer.frequency)
                }
            }
        )
    }

    companion object {
        val FADE_OUT_DURATION = 10.seconds
        private const val FADE_OUT_STEPS = 50
        private const val MAX_SLEEP_STEP = 0.02
        private const val MAX_SLEEP_STEPS_PER_SECOND = 20
        private const val SLEEP_GLIDE_SECONDS = 3.0
    }
}
