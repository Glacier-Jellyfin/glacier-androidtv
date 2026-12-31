package io.github.glacier_jellyfin.androidtv.ui.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.designsystem.BreadcrumbLevel
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillButton
import io.github.glacier_jellyfin.androidtv.core.log.ignoreErrors
import io.github.glacier_jellyfin.androidtv.ui.DetailBackdrop

/** Height of the part above the first row; focus there scrolls the page to the top. */
internal const val HEADER_REGION = 700

/** A level of a page's breadcrumb; with an [onClick] it opens that place and reads as "Open <label>". */
@Composable
internal fun crumbLevel(label: String, onClick: (() -> Unit)? = null) = BreadcrumbLevel(
    label,
    onClick,
    contentDescription = onClick?.let { stringResource(R.string.breadcrumb_open, label) },
)

/** The backdrop scrolls away with the page, as it sits at the top of the design's scroll container. */
@Composable
internal fun ScrollingBackdrop(
    url: String?,
    height: Int,
    listState: LazyListState,
    urls: List<String> = emptyList(),
) {
    val heightPx = with(LocalDensity.current) { height.dp.roundToPx() }
    // Derived, so the page recomposes only when the backdrop leaves or enters the view, not per scrolled pixel.
    val scrolledAway by remember(listState, heightPx) {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset >= heightPx
        }
    }
    DetailBackdrop(
        url = url,
        height = height,
        urls = urls,
        paused = scrolledAway,
        modifier = Modifier.graphicsLayer {
            translationY =
                if (listState.firstVisibleItemIndex == 0) {
                    -listState.firstVisibleItemScrollOffset.toFloat()
                } else {
                    -size.height
                }
        },
    )
}

@Composable
internal fun Title(
    text: String,
    size: Int,
    maxWidth: Int,
) {
    Text(
        text,
        style = GlacierText.display(size)
            .copy(lineHeight = (size * 1.03).sp, shadow = Shadow(Color(0x99000000), blurRadius = 30f)),
        color = GlacierColors.Ice,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = maxWidth.dp),
    )
}

@Composable
internal fun Overview(text: String, maxWidth: Int) {
    Text(
        text,
        style = GlacierText.body(21).copy(lineHeight = 34.sp),
        color = GlacierColors.Ice,
        maxLines = 4,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.widthIn(max = maxWidth.dp),
    )
}

@Composable
internal fun ErrorState(onRetry: () -> Unit, text: String = stringResource(R.string.detail_error)) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { ignoreErrors { focus.requestFocus() } }
    Column(
        Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
    ) {
        Text(text, style = GlacierText.display(30), color = GlacierColors.Ice)
        PillButton(
            stringResource(R.string.action_retry),
            onClick = onRetry,
            primary = true,
            modifier = Modifier.focusRequester(focus),
        )
    }
}
