package com.mustafakoceerr.justrelax.core.playback

import com.mustafakoceerr.justrelax.core.data.repository.SceneRepository
import com.mustafakoceerr.justrelax.core.data.repository.SoundRepository
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Plays a whole scene in one call: fetches the sounds that are not on the device yet (in parallel),
 * sets the scene and starts playback.
 */
class ScenePlayer(
    private val sceneRepository: SceneRepository,
    private val soundRepository: SoundRepository,
    private val playbackController: PlaybackController,
) {
    private val latestCall = MutableStateFlow(0)
    private val commit = Mutex()

    /**
     * Returns true once the scene plays. Sounds that cannot be prepared are left out; if none can,
     * or a newer call has taken over, returns false and leaves the playing scene alone. If the caller
     * is cancelled before the scene is set, nothing changes.
     */
    suspend fun play(scene: Scene): Boolean {
        val call = latestCall.updateAndGet()
        val ready = prepare(scene)
        if (ready.isEmpty()) return false

        return commit.withLock {
            currentCoroutineContext().ensureActive()
            if (latestCall.value != call) return@withLock false
            // Past the last cancellation point: the scene is set and played, or not touched at all.
            withContext(NonCancellable) {
                sceneRepository.replaceWith(Scene(scene.layers.filter { it.soundId in ready }))
                playbackController.play()
            }
            true
        }
    }

    /** The ids of the scene's sounds that are on the device, downloading the missing ones. */
    private suspend fun prepare(scene: Scene): Set<String> {
        val wanted = scene.layers.map { it.soundId }
        var known = soundRepository.getSounds().first().associateBy { it.id }
        if (wanted.any { it !in known }) {
            soundRepository.sync()
            known = soundRepository.getSounds().first().associateBy { it.id }
        }
        return coroutineScope {
            wanted.filter { it in known }.map { id ->
                async { id.takeIf { known.getValue(id).isDownloaded || soundRepository.download(id) } }
            }.awaitAll().filterNotNull().toSet()
        }
    }

    private fun MutableStateFlow<Int>.updateAndGet(): Int {
        var next = 0
        update { next = it + 1; next }
        return next
    }
}
