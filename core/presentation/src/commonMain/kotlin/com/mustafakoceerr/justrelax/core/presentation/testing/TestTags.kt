package com.mustafakoceerr.justrelax.core.presentation.testing

/**
 * Test tags the benchmarks (`:benchmark`) find views by. On Android they become resource ids
 * (`testTagsAsResourceId` in MainActivity), so they work in every language; iOS uses the same ids as
 * accessibility identifiers. Keep them in sync with the copy in the benchmark module.
 */
object TestTags {
    const val CONSENT_ACCEPT = "consent_accept"
    const val CONSENT_DECLINE = "consent_decline"

    /** Leaves the introduction shown at the first start. */
    const val ONBOARDING_SKIP = "onboarding_skip"

    /** Only iOS uses this (the category chips); Android has no category tabs any more. */
    const val CATEGORY_TAB = "category_tab"
    const val SOUND_GRID = "sound_grid"
    const val SOUND_CARD = "sound_card"
    const val VOLUME_SLIDER = "volume_slider"

    const val TIMER_WHEEL_HOUR = "timer_wheel_hour"
    const val TIMER_WHEEL_MINUTE = "timer_wheel_minute"
    const val TIMER_WHEEL_SECOND = "timer_wheel_second"
    const val TIMER_START = "timer_start"
    const val TIMER_CANCEL = "timer_cancel"

    /** The mini player's sleep timer chip, which opens the timer. */
    const val MINI_PLAYER_TIMER = "mini_player_timer"

    /** The sleep timer card in the scene panel. */
    const val SCENE_SLEEP_TIMER = "scene_sleep_timer"

    /** `tab_home`, `tab_library`, `tab_ai` */
    fun tab(name: String): String = "tab_${name.lowercase()}"
}
