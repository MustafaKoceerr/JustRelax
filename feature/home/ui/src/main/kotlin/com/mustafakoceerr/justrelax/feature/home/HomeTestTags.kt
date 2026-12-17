package com.mustafakoceerr.justrelax.feature.home

/** Tags for UI tests of the Scenes screen. */
object HomeTestTags {
    const val GRID = "home_grid"
    const val SETTINGS = "home_settings"
    const val DELETE = "home_delete"

    fun preset(id: String) = "home_preset_$id"
    fun saved(id: Long) = "home_saved_$id"

    /** A scene offered on the introduction's last page. */
    fun choice(id: String) = "home_choice_$id"
}
