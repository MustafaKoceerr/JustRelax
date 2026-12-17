package com.mustafakoceerr.justrelax.feature.home.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mustafakoceerr.justrelax.core.presentation.testing.TestTags
import com.mustafakoceerr.justrelax.core.ui.components.JustRelaxBackground
import com.mustafakoceerr.justrelax.feature.home.ui.R
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

/** The introduction at the first start; [onDone] opens the app, with the chosen scene playing if any. */
@Composable
fun OnboardingRoute(onDone: () -> Unit, viewModel: OnboardingViewModel = koinViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isDone) { if (uiState.isDone) onDone() }

    OnboardingScreen(uiState = uiState, onChoose = viewModel::choose, onSkip = viewModel::skip)
}

/**
 * Three pages: the ready-made scenes, making them one's own, and a question whose answer starts a
 * scene. Every page can be skipped.
 */
@Composable
internal fun OnboardingScreen(uiState: OnboardingUiState, onChoose: (id: String) -> Unit, onSkip: () -> Unit) {
    val pager = rememberPagerState { PAGE_COUNT }
    val scope = rememberCoroutineScope()
    val isLast = pager.currentPage == PAGE_COUNT - 1

    BackHandler(enabled = pager.currentPage > 0) { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }

    JustRelaxBackground {
        Column(modifier = Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.fillMaxWidth().height(BAR_HEIGHT).padding(horizontal = 8.dp), contentAlignment = Alignment.CenterEnd) {
                // The last page has its own way out, below the choices.
                if (!isLast) {
                    TextButton(onClick = onSkip, modifier = Modifier.testTag(TestTags.ONBOARDING_SKIP)) {
                        Text(stringResource(R.string.onboarding_skip))
                    }
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                when (page) {
                    0 -> Page(stringResource(R.string.onboarding_scenes_title), stringResource(R.string.onboarding_scenes_body)) {
                        ScenesPicture()
                    }
                    1 -> Page(stringResource(R.string.onboarding_mix_title), stringResource(R.string.onboarding_mix_body)) {
                        MixPicture()
                    }
                    else -> ChoicePage(uiState, onChoose)
                }
            }
            PageDots(current = pager.currentPage, modifier = Modifier.padding(vertical = 16.dp))
            Box(
                modifier = Modifier
                    .widthIn(max = CONTENT_MAX_WIDTH)
                    .fillMaxWidth()
                    .heightIn(min = BAR_HEIGHT)
                    .padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isLast) {
                    TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = BUTTON_HEIGHT)) {
                        Text(stringResource(R.string.onboarding_browse))
                    }
                } else {
                    Button(
                        onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
                        modifier = Modifier.fillMaxWidth().heightIn(min = BUTTON_HEIGHT),
                    ) {
                        Text(stringResource(R.string.onboarding_next), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChoicePage(uiState: OnboardingUiState, onChoose: (id: String) -> Unit) {
    PageColumn {
        PageText(stringResource(R.string.onboarding_choice_title), stringResource(R.string.onboarding_choice_body))
        Spacer(Modifier.height(24.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            uiState.choices.forEach { preset ->
                ChoiceCard(
                    preset = preset,
                    isStarting = uiState.startingId == preset.id,
                    enabled = uiState.startingId == null,
                    onClick = { onChoose(preset.id) },
                )
            }
        }
        if (uiState.hasPlayFailed) {
            Text(
                text = stringResource(R.string.home_play_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp).semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
    }
}

@Composable
private fun Page(title: String, body: String, picture: @Composable () -> Unit) {
    PageColumn {
        // The text says what the picture shows.
        Box(Modifier.clearAndSetSemantics { }) { picture() }
        Spacer(Modifier.height(40.dp))
        PageText(title, body)
    }
}

/** A page's content in the middle of the screen, scrolling when it does not fit. */
@Composable
private fun PageColumn(content: @Composable () -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val minHeight = maxHeight
        Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(
                modifier = Modifier
                    .widthIn(max = CONTENT_MAX_WIDTH)
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) { content() }
        }
    }
}

@Composable
private fun PageText(title: String, body: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        modifier = Modifier.semantics { heading() },
    )
    Spacer(Modifier.height(12.dp))
    Text(
        text = body,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun PageDots(current: Int, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.onboarding_page, current + 1, PAGE_COUNT)
    Row(
        modifier = modifier.clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(PAGE_COUNT) { page ->
            val width by animateDpAsState(if (page == current) 24.dp else 8.dp, label = "DotWidth")
            val color by animateColorAsState(
                if (page == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                label = "DotColor",
            )
            Box(Modifier.size(width, 8.dp).background(color, CircleShape))
        }
    }
}

private const val PAGE_COUNT = 3
private val BAR_HEIGHT = 56.dp
private val BUTTON_HEIGHT = 52.dp
private val CONTENT_MAX_WIDTH = 480.dp
