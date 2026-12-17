package com.mustafakoceerr.justrelax.core.model

import com.mustafakoceerr.justrelax.core.model.soundscape.Scene

/** When a ready-made scene suits: the groups on the home screen. */
enum class SceneMood { SLEEP, FOCUS, UNWIND }

/** A ready-made scene shipped with the app. [id] is stable; its name is the string `preset_<id>`. */
data class PresetScene(val id: String, val mood: SceneMood, val scene: Scene)
