package com.mustafakoceerr.justrelax.core.data.repository

import com.mustafakoceerr.justrelax.core.model.soundscape.Scene

class FakeLastSceneStore(var kept: Scene? = null) : LastSceneStore {
    var saves = 0
        private set
    var clears = 0
        private set

    /** Thrown by save and clear while set. */
    var failure: Exception? = null

    override suspend fun load(): Scene = kept ?: Scene.EMPTY

    override suspend fun save(scene: Scene) {
        failure?.let { throw it }
        saves++
        kept = scene
    }

    override suspend fun clear() {
        failure?.let { throw it }
        clears++
        kept = null
    }
}
