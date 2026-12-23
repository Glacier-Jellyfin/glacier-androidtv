package io.github.glacier_jellyfin.androidtv.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.core.data.media.CastMember
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierCard
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape
import io.github.glacier_jellyfin.androidtv.core.designsystem.focusFrame

/** Cast member: round portrait (or initial), name and character. */
@Composable
fun CastCard(person: CastMember, onClick: () -> Unit) = CastCard(person.name, person.role, person.imageUrl, onClick)

/** Round portrait of a person: the [imageUrl] over a gradient with the name's initial. [decoration] sits between size and clip. */
@Composable
fun CastPortrait(
    name: String,
    imageUrl: String?,
    size: Int,
    modifier: Modifier = Modifier,
    decoration: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    Box(
        modifier
            .size(size.dp)
            .then(decoration)
            .clip(PillShape)
            .background(Brush.linearGradient(listOf(accent.deep, GlacierColors.Void))),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), style = GlacierText.display(38), color = GlacierColors.Ice)
        if (imageUrl != null) Artwork(imageUrl, Modifier.fillMaxSize())
    }
}

@Composable
fun CastCard(
    name: String,
    role: String?,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccent.current
    val size = LocalCardSizes.current.castSize
    GlacierCard(onClick = onClick, modifier = modifier.width((size + 18).dp)) { focused ->
        CastPortrait(
            name,
            imageUrl,
            size,
            Modifier.align(Alignment.CenterHorizontally),
            decoration = Modifier.focusFrame(focused, PillShape),
        )
        Text(
            name,
            style = GlacierText.body(17, FontWeight.SemiBold),
            color = if (focused) accent.main else GlacierColors.Ice,
            textAlign = TextAlign.Center,
            maxLines = 2,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        role?.let {
            Text(
                it,
                style = GlacierText.body(15),
                color = GlacierColors.Mist,
                textAlign = TextAlign.Center,
                maxLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
