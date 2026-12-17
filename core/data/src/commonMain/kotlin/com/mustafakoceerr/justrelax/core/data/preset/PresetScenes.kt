package com.mustafakoceerr.justrelax.core.data.preset

import com.mustafakoceerr.justrelax.core.model.PresetScene
import com.mustafakoceerr.justrelax.core.model.SceneMood
import com.mustafakoceerr.justrelax.core.model.soundscape.EventFrequency
import com.mustafakoceerr.justrelax.core.model.soundscape.Layer
import com.mustafakoceerr.justrelax.core.model.soundscape.Scene

/**
 * The ready-made scenes. Ids are stable (the name of each is the string `preset_<id>`). A scene's
 * main sound is at 0.7, the other beds at 0.3 to 0.5, music at 0.4 to 0.5, events at 0.3 to 0.5.
 */
object PresetScenes {

    private fun bed(soundId: String, volume: Float) = Layer.Bed(soundId, volume)

    private fun event(soundId: String, volume: Float, frequency: EventFrequency = EventFrequency.NORMAL) =
        Layer.Event(soundId, volume, frequency)

    private fun preset(id: String, mood: SceneMood, vararg layers: Layer) =
        PresetScene(id, mood, Scene(layers.toList()))

    val all: List<PresetScene> = listOf(
        // Sleep
        preset(
            "tent_rain", SceneMood.SLEEP,
            bed("rain_tent", 0.7f), bed("nature_crickets", 0.3f), event("rain_thunder", 0.4f, EventFrequency.RARE),
        ),
        preset(
            "winter_sea", SceneMood.SLEEP,
            bed("travel_ship", 0.7f), bed("water_ocean", 0.4f), bed("rain_heavy", 0.3f), bed("air_howling", 0.3f),
            event("foghorn", 0.4f, EventFrequency.RARE),
        ),
        preset(
            "snow_cabin", SceneMood.SLEEP,
            bed("air_snowstorm", 0.7f), bed("nature_campfire", 0.5f), bed("asmr_cat_purr", 0.4f),
        ),
        preset(
            "deep_sleep", SceneMood.SLEEP,
            bed("noise_brown", 0.7f), bed("noise_fan", 0.4f), bed("water_deep", 0.3f),
        ),
        preset(
            "river_night", SceneMood.SLEEP,
            bed("water_river", 0.7f), bed("nature_crickets", 0.4f),
            event("owl", 0.4f, EventFrequency.RARE), event("nature_frogs", 0.3f),
        ),
        preset(
            "night_drive", SceneMood.SLEEP,
            bed("travel_car", 0.7f), bed("rain_roof", 0.5f), event("rain_thunder", 0.4f, EventFrequency.RARE),
        ),
        preset(
            "lullaby", SceneMood.SLEEP,
            bed("music_box", 0.7f), bed("rain_light", 0.3f), event("zen_wind_chime", 0.3f),
        ),
        // Focus
        preset(
            "rainy_cafe", SceneMood.FOCUS,
            bed("city_cafe", 0.7f), bed("rain_window", 0.4f), event("asmr_page_turn", 0.3f),
        ),
        preset(
            "night_library", SceneMood.FOCUS,
            bed("city_library", 0.7f), bed("rain_light", 0.3f),
            event("asmr_pencil", 0.3f), event("asmr_page_turn", 0.3f),
        ),
        preset(
            "night_train", SceneMood.FOCUS,
            bed("travel_train", 0.7f), bed("rain_window", 0.4f), event("city_bells", 0.3f, EventFrequency.RARE),
        ),
        preset(
            "night_flight", SceneMood.FOCUS,
            bed("travel_plane_cabin", 0.7f), bed("noise_brown", 0.4f),
        ),
        preset(
            "lofi_study", SceneMood.FOCUS,
            bed("music_lofi", 0.5f), bed("vinyl_crackle", 0.3f), bed("rain_window", 0.4f),
            event("asmr_page_turn", 0.3f),
        ),
        preset(
            "late_office", SceneMood.FOCUS,
            bed("noise_ac", 0.7f), bed("asmr_typing", 0.4f), bed("clock_tick", 0.3f),
        ),
        // Unwind
        preset(
            "summer_camp", SceneMood.UNWIND,
            bed("nature_campfire", 0.7f), bed("nature_crickets", 0.4f), bed("air_breeze", 0.3f),
            event("owl", 0.4f, EventFrequency.RARE), event("nature_frogs", 0.3f),
        ),
        preset(
            "beach_morning", SceneMood.UNWIND,
            bed("water_ocean", 0.7f), bed("air_breeze", 0.3f),
            event("nature_seagulls", 0.4f), event("zen_wind_chime", 0.3f),
        ),
        preset(
            "forest_creek", SceneMood.UNWIND,
            bed("water_creek", 0.7f), bed("nature_leaves", 0.4f), event("nature_birds", 0.4f),
        ),
        preset(
            "rain_piano", SceneMood.UNWIND,
            bed("rain_window", 0.7f), bed("music_piano", 0.5f), event("rain_thunder", 0.4f, EventFrequency.RARE),
        ),
        preset(
            "waterfall_meadow", SceneMood.UNWIND,
            bed("water_waterfall", 0.7f), bed("nature_meadow", 0.4f), event("nature_birds", 0.4f),
        ),
        preset(
            "meditation", SceneMood.UNWIND,
            bed("music_ambient", 0.5f), bed("air_breeze", 0.3f),
            event("zen_tibetan_bowl", 0.4f, EventFrequency.RARE), event("zen_wind_chime", 0.3f),
        ),
    )
}
