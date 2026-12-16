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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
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
 * at start never wipes the record. Emptying the scene deletes it.
 *
 * Sounds still being prepared (e.g. after an update) are waited for up to [installWait]. A
 * sound that is only late, not deleted, is left out of the scene but stays in the record until
 * the user changes the scene.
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
    fun start(): Job {
        val editsAtStart = scenes.userEdits
        return scope.launch { persist(heldBack = restore(editsAtStart)) }
    }

    /** Returns the scene the record must be kept for, if the restore left sounds out only because they are late. */
    private suspend fun restore(editsAtStart: Int): Scene? {
        val saved = store.load()
        if (saved.layers.isEmpty()) return null

        val installed = withTimeoutOrNull(installWait) {
            installer.install().join()
            installer.succeeded
        } ?: false
        if (!scenes.restore(saved, editsAtStart)) return null

        val restored = scenes.scene.value
        val missing = saved.layers.map { it.soundId } - restored.layers.map { it.soundId }.toSet()
        if (missing.isEmpty()) return null
        val catalog = soundRepository.getSounds().first().map { it.id }.toSet()
        // Without a finished install the catalog may be incomplete, so nothing proves a sound is gone.
        return restored.takeIf { !installed || missing.any { it in catalog } }
    }

    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    private suspend fun persist(heldBack: Scene?) {
        var held = heldBack
        scenes.scene
            .debounce { if (it.layers.isEmpty()) 0L else saveDelay.inWholeMilliseconds }
            .collect { scene ->
                if (held != null) {
                    if (scene == held) return@collect
                    held = null
                }
                if (scene.layers.isEmpty()) store.clear() else store.save(scene)
            }
    }
}
