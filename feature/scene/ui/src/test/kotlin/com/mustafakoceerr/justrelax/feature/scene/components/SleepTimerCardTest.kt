package com.mustafakoceerr.justrelax.feature.scene.components

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h900dp")
class SleepTimerCardTest {

    @get:Rule
    val compose = createComposeRule()

    private val started = mutableListOf<Long>()

    private fun show() {
        compose.setContent {
            SleepTimerCard(timerRemaining = { null }, onStart = { started += it }, onExtend = {}, onCancel = {})
        }
    }

    @Test
    fun aUsualLength_isReadAsAButton_notAsSomethingToSelect() {
        show()

        compose.onNodeWithContentDescription("Start sleep timer for 30", substring = true)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button))
            .assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Selected))
    }

    @Test
    fun tappingAUsualLength_startsTheTimerForThatLong() {
        show()

        compose.onNodeWithContentDescription("Start sleep timer for 45", substring = true).performClick()

        assertEquals(listOf(45 * 60L), started)
    }
}
