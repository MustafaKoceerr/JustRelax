package com.mustafakoceerr.justrelax.feature.ai.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.mustafakoceerr.justrelax.feature.ai.ui.R

/**
 * The OpenAI notice in one line under the prompt field, always on screen: what the user writes and
 * the names of their sounds go to OpenAI, which may use them to improve its models. The whole line
 * (at least 48 dp tall) opens the privacy policy; its last word is also a link for screen readers.
 */
@Composable
fun AiDataNoticeLine(onOpenPrivacyPolicy: () -> Unit, modifier: Modifier = Modifier) {
    val linkColor = MaterialTheme.colorScheme.primary
    val linkText = stringResource(R.string.ai_data_notice_link)
    val text = buildAnnotatedString {
        append(stringResource(R.string.ai_data_notice_line))
        append(" ")
        withLink(
            LinkAnnotation.Clickable(
                tag = "privacy",
                styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                linkInteractionListener = { onOpenPrivacyPolicy() },
            ),
        ) { append(linkText) }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clickable(onClickLabel = linkText, onClick = onOpenPrivacyPolicy),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}
