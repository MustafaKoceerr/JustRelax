package com.mustafakoceerr.justrelax.core.data.repository

import com.mustafakoceerr.justrelax.core.data.factory.createDataStore
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene
import com.mustafakoceerr.justrelax.core.testing.TestDispatcherProvider
import com.mustafakoceerr.justrelax.core.testing.testDispatchers
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LastSceneStoreTest {

    private val directory: File = createTempDirectory("last-scene").toFile()
    private val scene = Scene(listOf(Layer.Bed("v1:rain", 0.4f), Layer.Event("owl", 0.6f, EventFrequency.RARE)))

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun store(dispatchers: TestDispatcherProvider) = DataStoreLastSceneStore(
        dataStore = createDataStore(producePath = { directory.resolve("state.preferences_pb").path }),
        dispatchers = dispatchers,
    )

    @Test
    fun aSavedScene_isLoadedWithEveryLevel_andClearedAway() = runTest {
        val store = store(testDispatchers())

        store.save(scene)
        assertEquals(scene, store.load())

        store.clear()
        assertEquals(Scene.EMPTY, store.load())
    }

    @Test
    fun aDamagedOrOldRecord_isAnEmptyScene() {
        listOf(
            null, "", "garbage", "2;rain|B|0.5", "1;rain|B", "1;rain|B|loud", "1;rain|B|1.5", "1;rain|X|0.5",
            "1;owl|E|0.5|SOMETIMES", "1;rain|B|0.5;rain|B|0.5", "1;|B|0.5",
        ).forEach { record ->
            assertEquals(Scene.EMPTY, DataStoreLastSceneStore.decode(record), "record: $record")
        }
    }

    @Test
    fun theFormat_roundTrips() {
        assertEquals(scene, DataStoreLastSceneStore.decode(DataStoreLastSceneStore.encode(scene)))
        assertEquals(Scene.EMPTY, DataStoreLastSceneStore.decode(DataStoreLastSceneStore.encode(Scene.EMPTY)))
    }
}
