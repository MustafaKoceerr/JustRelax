package com.mustafakoceerr.justrelax.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.mustafakoceerr.justrelax.core.common.dispatcher.DispatcherProvider
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** The scene the user left, to bring back at the next start. */
interface LastSceneStore {
    /** The kept scene; a missing, old or damaged record is an empty scene. */
    suspend fun load(): Scene

    suspend fun save(scene: Scene)

    suspend fun clear()
}

internal class DataStoreLastSceneStore(
    private val dataStore: DataStore<Preferences>,
    private val dispatchers: DispatcherProvider,
) : LastSceneStore {

    override suspend fun load(): Scene = withContext(dispatchers.io) {
        try {
            decode(dataStore.data.first()[KEY_LAST_SCENE])
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Scene.EMPTY
        }
    }

    override suspend fun save(scene: Scene) {
        withContext(dispatchers.io) { dataStore.edit { it[KEY_LAST_SCENE] = encode(scene) } }
    }

    override suspend fun clear() {
        withContext(dispatchers.io) { dataStore.edit { it.remove(KEY_LAST_SCENE) } }
    }

    internal companion object {
        private val KEY_LAST_SCENE = stringPreferencesKey("last_scene")
        private const val VERSION = "1"

        /** `1;id|B|volume;id|E|volume|FREQUENCY` */
        fun encode(scene: Scene): String = (listOf(VERSION) + scene.layers.map { layer ->
            when (layer) {
                is Layer.Bed -> "${layer.soundId}|B|${layer.volume}"
                is Layer.Event -> "${layer.soundId}|E|${layer.volume}|${layer.frequency.name}"
            }
        }).joinToString(";")

        /** Anything that does not read back exactly is an empty scene. */
        fun decode(record: String?): Scene = try {
            val parts = record?.split(';').orEmpty()
            if (parts.firstOrNull() != VERSION) Scene.EMPTY
            else Scene(parts.drop(1).map { layer ->
                val fields = layer.split('|')
                val volume = fields[2].toFloat()
                when {
                    fields[0].isEmpty() || volume !in 0f..1f -> error("bad layer")
                    fields[1] == "B" && fields.size == 3 -> Layer.Bed(fields[0], volume)
                    fields[1] == "E" && fields.size == 4 -> Layer.Event(fields[0], volume, EventFrequency.valueOf(fields[3]))
                    else -> error("bad layer")
                }
            })
        } catch (e: Exception) {
            Scene.EMPTY
        }
    }
}

/**
 * Keeps the scene across app starts. At start it sets up the kept scene (never plays it), then
 * saves every change after [saveDelay]. The user always wins: a scene or sound started before the
 * restore finishes is kept, and nothing is saved until the restore is over, so the empty scene
 * at start never wipes the record. Emptying the scene deletes it. A failed save is skipped; the
 * next change saves again.
 *
 * If a kept sound is not on the device yet (e.g. after an update), the restore waits for the
 * install up to [installWait]. Sounds that are still late are left out of the scene and kept in
 * the record; when they arrive they join the scene, unless the user changed which sounds play.
 * Changing only levels never drops them.
 */
class SceneKeeper(
    private val scenes: InMemorySceneRepository,
    private val store: LastSceneStore,
    private val soundRepository: SoundRepository,
    private val installer: StarterPackInstaller,
    private val scope: CoroutineScope,
    private val installWait: Duration = 10.seconds,
    private val saveDelay: Duration = 1.seconds,
) {
    /** A restored scene that lacks sounds which may still turn up: the record keeps [missing]. */
    private class Pending(val saved: Scene, val baseline: Scene, val missing: List<Layer>, val soundEditsSeen: Int)

    private val pending = MutableStateFlow<Pending?>(null)

    fun start(): Job {
        val editsAtStart = scenes.userEdits
        val soundEditsAtStart = scenes.userSoundEdits.value
        return scope.launch {
            val lateInstall = restore(store.load(), editsAtStart, soundEditsAtStart)
            coroutineScope {
                if (lateInstall) launch { restoreWhenInstalled() }
                persist()
            }
        }
    }

    /** Returns whether the install is still running, so late sounds are worth waiting for. */
    private suspend fun restore(saved: Scene, editsAtStart: Int, soundEditsAtStart: Int): Boolean {
        if (saved.layers.isEmpty()) return false

        val onDevice = soundRepository.getSounds().first().filter { it.isDownloaded }.map { it.id }.toSet()
        val install = installer.install()
        val finished = saved.layers.all { it.soundId in onDevice } ||
            withTimeoutOrNull(installWait) { install.join() } != null
        val restored = scenes.restore(saved, editsAtStart) ?: return false
        // A restore only succeeds if the user did nothing, so the sound edits are still those of the start.
        pending.value = pendingFor(saved, restored, soundEditsAtStart)
        return !finished && pending.value != null
    }

    private suspend fun restoreWhenInstalled() {
        val before = pending.value ?: return
        installer.install().join()
        val restored = scenes.restoreMissing(before.saved, before.soundEditsSeen)
        // Not the user's scene any more, or nothing arrived: the record follows the user.
        pending.value = if (restored == null) null else pendingFor(before.saved, restored, before.soundEditsSeen)
    }

    /** What the record must keep: sounds left out only because they are late, not because they are gone. */
    private suspend fun pendingFor(saved: Scene, restored: Scene, soundEditsSeen: Int): Pending? {
        val missing = saved.layers.filter { restored.layer(it.soundId) == null }
        if (missing.isEmpty()) return null
        val catalog = soundRepository.getSounds().first().map { it.id }.toSet()
        // Without a finished install the catalog may be incomplete, so nothing proves a sound is gone.
        val late = !installer.succeeded || missing.any { it.soundId in catalog }
        return if (late) Pending(saved, restored, missing, soundEditsSeen) else null
    }

    @OptIn(FlowPreview::class)
    private suspend fun persist() {
        // Also on a change of sounds that ends where it began (play, then stop all): it must still be saved.
        combine(scenes.scene, scenes.userSoundEdits) { scene, _ -> scene }
            .debounce { if (it.layers.isEmpty()) 0L else saveDelay.inWholeMilliseconds }
            .collect { scene ->
                val held = pending.value?.takeIf { it.soundEditsSeen == scenes.userSoundEdits.value }
                val toSave = when {
                    held == null -> scene.also { pending.value = null }
                    scene == held.baseline -> return@collect
                    else -> Scene(scene.layers + held.missing)
                }
                try {
                    if (toSave.layers.isEmpty()) store.clear() else store.save(toSave)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Saving is best effort; the next change tries again.
                }
            }
    }
}
