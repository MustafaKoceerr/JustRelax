package com.mustafakoceerr.justrelax.core.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * The text of a field whose edits go to a ViewModel and come back through its state. They come back
 * a moment late, so a field showing that state directly falls back to the older text under a quick
 * typist and mixes the letters up. This one shows each edit at once and ignores it when it returns;
 * a text it never sent (a tapped suggestion, say) replaces what is shown.
 */
@Stable
class FieldText(initial: String) {
    var value by mutableStateOf(initial)
        private set

    private val sent = ArrayDeque<String>()

    fun edit(text: String) {
        value = text
        sent.addLast(text)
    }

    fun receive(text: String) {
        val index = sent.indexOf(text)
        if (index >= 0) {
            repeat(index + 1) { sent.removeFirst() }
        } else {
            sent.clear()
            value = text
        }
    }
}

/** A [FieldText] that follows [text], the ViewModel's copy. */
@Composable
fun rememberFieldText(text: String): FieldText {
    val field = remember { FieldText(text) }
    LaunchedEffect(text) { field.receive(text) }
    return field
}
