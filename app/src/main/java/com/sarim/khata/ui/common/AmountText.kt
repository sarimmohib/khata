package com.sarim.khata.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.domain.Text as DomainText
import com.sarim.khata.ui.theme.Palette

/**
 * The app's shared small pieces.
 *
 * The avatar lives with the other components in `ui/components`, where every screen
 * imports it from; this file keeps only the two controls that have no better home.
 */

/** The eye toggle used by the privacy setting and the home summary. */
@Composable
fun VisibilityToggle(
    hidden: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Icon(
        imageVector = if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
        contentDescription = if (hidden) "Show amounts" else "Hide amounts",
        modifier = modifier
            .size(24.dp)
            .clickable(onClick = onToggle)
            .padding(2.dp),
        tint = Palette.Ink,
    )
}

/** A small tinted circle with a glyph, used where an avatar would be too heavy. */
@Composable
fun TintDot(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
) {
    val initials = DomainText.initials(name)
    val tint = Palette.Accents[(initials.hashCode() and 0x7FFFFFFF) % Palette.Accents.size]
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(tint)
            .border(0.8.dp, Color.White.copy(alpha = if (Palette.isDark) 0.12f else 0.60f), CircleShape)
            .clearAndSetSemantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials.take(1),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.42f).sp,
        )
    }
}

/** A row that pairs a label with a value, for compact detail lists. */
@Composable
fun LabelledValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Palette.Ink,
) {
    Row(
        modifier = modifier.padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            color = Palette.Muted,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = valueColor,
        )
    }
}
