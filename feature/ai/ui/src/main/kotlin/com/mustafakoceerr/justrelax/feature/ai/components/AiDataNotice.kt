package com.mustafakoceerr.justrelax.feature.ai.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.mustafakoceerr.justrelax.feature.ai.ui.R

/**
 * The OpenAI notice in one line under the prompt field, always on screen: the text goes to OpenAI,
 * which may use it to improve its models. Its last word opens the privacy policy.
 */
@Composable
fun AiDataNoticeLine(onOpenPrivacyPolicy: () -> Unit, modifier: Modifier = Modifier) {
    val linkColor = MaterialTheme.colorScheme.primary
    val text = buildAnnotatedString {
        append(stringResource(R.string.ai_data_notice_line))
        append(" ")
        withLink(
            LinkAnnotation.Clickable(
                tag = "privacy",
                styles = TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)),
                linkInteractionListener = { onOpenPrivacyPolicy() },
            ),
        ) { append(stringResource(R.string.ai_data_notice_link)) }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}
