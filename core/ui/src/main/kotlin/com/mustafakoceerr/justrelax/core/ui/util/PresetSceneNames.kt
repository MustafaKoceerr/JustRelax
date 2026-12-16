package com.mustafakoceerr.justrelax.core.ui.util

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.mustafakoceerr.justrelax.core.ui.R

/** The ready-made scene's name in the app's language; an unknown [id] is returned as it is. */
@Composable
fun presetSceneName(id: String): String {
    val res = presetSceneNameRes(id) ?: return id
    return stringResource(res)
}

@StringRes
private fun presetSceneNameRes(id: String): Int? = when (id) {
        "tent_rain" -> R.string.preset_tent_rain
        "winter_sea" -> R.string.preset_winter_sea
        "snow_cabin" -> R.string.preset_snow_cabin
        "deep_sleep" -> R.string.preset_deep_sleep
        "river_night" -> R.string.preset_river_night
        "night_drive" -> R.string.preset_night_drive
        "lullaby" -> R.string.preset_lullaby
        "rainy_cafe" -> R.string.preset_rainy_cafe
        "night_library" -> R.string.preset_night_library
        "night_train" -> R.string.preset_night_train
        "night_flight" -> R.string.preset_night_flight
        "lofi_study" -> R.string.preset_lofi_study
        "late_office" -> R.string.preset_late_office
        "summer_camp" -> R.string.preset_summer_camp
        "beach_morning" -> R.string.preset_beach_morning
        "forest_creek" -> R.string.preset_forest_creek
        "rain_piano" -> R.string.preset_rain_piano
        "waterfall_meadow" -> R.string.preset_waterfall_meadow
        "meditation" -> R.string.preset_meditation
        else -> null
}
