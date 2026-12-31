package io.github.glacier_jellyfin.androidtv.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import io.github.glacier_jellyfin.androidtv.R
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierClickable
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierColors
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierIcons
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierShapes
import io.github.glacier_jellyfin.androidtv.core.designsystem.GlacierText
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalAccent
import io.github.glacier_jellyfin.androidtv.core.designsystem.LocalReduceMotion
import io.github.glacier_jellyfin.androidtv.core.designsystem.PillShape

private const val PULSE_MS = 900
private const val PULSE_SCALE = 1.18f

/**
 * The design's text field (104 high): optional label above, icon, value in mono
 * and an "OK" tag that turns into "Typing …" while the system keyboard is open.
 * Selecting it opens the system keyboard; the text is never edited in place.
 * A long [value] shows its end, a long [placeholder] its beginning.
 */
@Composable
fun InputField(
    label: String?,
    icon: ImageVector,
    value: String,
    placeholder: String,
    editing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    masked: Boolean = false,
    focusRequester: FocusRequester? = null,
    /** Where Down goes; the design moves to the first button, not the nearest one. */
    down: FocusRequester? = null,
    /** Off to leave the tag's room to the text. */
    showTag: Boolean = true,
    /** The icon breathes gently, unless motion is reduced. */
    pulsingIcon: Boolean = false,
) {
    val accent = LocalAccent.current.main
    val shape = RoundedCornerShape(GlacierShapes.RadiusSm)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (label != null) {
            Text(
                label.uppercase(),
                style = GlacierText.body(16).copy(letterSpacing = 0.08.em),
                color = GlacierColors.Mist,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
        GlacierClickable(
            onClick = onClick,
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .then(focusRequester?.let { Modifier.focusRequester(it) } ?: Modifier)
                .then(down?.let { target -> Modifier.focusProperties { this.down = target } } ?: Modifier),
            unfocusedBorder = GlacierColors.GlassBorder,
            scaleOnFocus = false,
        ) { focused ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(shape)
                    .background(if (editing) accent.copy(alpha = 0.1f) else GlacierColors.GlassFill)
                    .padding(start = 30.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(22.dp),
            ) {
                FieldIcon(icon, pulsing = pulsingIcon)
                Row(
                    Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    val shown = if (masked) "•".repeat(value.length) else value
                    // The caret sits where typing continues: before the placeholder, after the text.
                    if (editing && shown.isEmpty()) Caret()
                    Text(
                        shown.ifEmpty { placeholder },
                        style = GlacierText.mono(28),
                        color = if (shown.isEmpty()) GlacierColors.Mist else GlacierColors.Ice,
                        maxLines = 1,
                        overflow = if (shown.isEmpty()) TextOverflow.Ellipsis else TextOverflow.StartEllipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (editing && shown.isNotEmpty()) Caret()
                }
                if (showTag) FieldTag(focused = focused, editing = editing)
            }
        }
    }
}

@Composable
private fun FieldIcon(icon: ImageVector, pulsing: Boolean) {
    val motion = if (pulsing && !LocalReduceMotion.current) {
        val pulse = rememberInfiniteTransition(label = "icon")
        val scale = pulse.animateFloat(
            initialValue = 1f,
            targetValue = PULSE_SCALE,
            animationSpec = infiniteRepeatable(tween(PULSE_MS), RepeatMode.Reverse),
            label = "iconScale",
        )
        Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
    } else {
        Modifier
    }
    Icon(icon, contentDescription = null, tint = LocalAccent.current.main, modifier = motion.size(30.dp))
}

@Composable
private fun Caret() {
    val pulse = rememberInfiniteTransition(label = "caret")
    val alpha by pulse.animateFloat(0.5f, 1f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "caretAlpha")
    Box(Modifier.width(2.dp).height(34.dp).alpha(alpha).background(LocalAccent.current.main))
}

@Composable
private fun FieldTag(focused: Boolean, editing: Boolean) {
    val accent = LocalAccent.current.main
    val solid = focused && !editing
    val foreground = when {
        solid -> GlacierColors.Void
        focused -> GlacierColors.Ice
        else -> GlacierColors.Mist
    }
    Row(
        Modifier
            .height(52.dp)
            .clip(PillShape)
            .background(if (solid) accent else GlacierColors.GlassFill2)
            .border(1.dp, if (solid) accent else GlacierColors.GlassBorder2, PillShape)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(GlacierIcons.Keyboard, contentDescription = null, tint = foreground, modifier = Modifier.size(22.dp))
        Text(
            stringResource(if (editing) R.string.field_typing else R.string.field_ok),
            style = GlacierText.body(17, FontWeight.SemiBold),
            color = foreground,
        )
    }
}
