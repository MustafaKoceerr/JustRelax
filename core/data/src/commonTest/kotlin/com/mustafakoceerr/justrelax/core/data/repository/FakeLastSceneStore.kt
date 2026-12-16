package com.mustafakoceerr.justrelax.core.data.repository

import com.mustafakoceerr.justrelax.core.model.soundscape.Scene

class FakeLastSceneStore(var kept: Scene? = null) : LastSceneStore {
    var saves = 0
        private set
    var clears = 0
        private set

    override suspend fun load(): Scene = kept ?: Scene.EMPTY

    override suspend fun save(scene: Scene) {
        saves++
        kept = scene
    }

    override suspend fun clear() {
        clears++
        kept = null
    }
}
