package com.sarim.khata.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.ui.LocalMotionEnabled
import com.sarim.khata.ui.Motion
import com.sarim.khata.ui.theme.Palette
import kotlin.math.roundToInt

/** Small label — the app's connective tissue. */
@Composable
fun MonoLabel(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Palette.Muted,
    size: Int = 9,
    weight: FontWeight = FontWeight.Medium,
) {
    // Material You has no tracked-out mono captions: the same labels read as
    // ordinary small text, two points larger.
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontFamily = FontFamily.Default,
        fontWeight = weight,
        fontSize = maxOf(size + 2, 11).sp,
        letterSpacing = 0.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** "NEW ENTRY" reads as "New entry" where Material does the talking. */
private fun sentence(text: String): String =
    if (text.any { it.isLowerCase() }) {
        text
    } else {
        text.lowercase().replaceFirstChar { it.titlecase() }
    }

/** Static labels: sentence case, because Material does the talking. */
@Composable
fun uiLabel(text: String): String = sentence(text)

/** 1px rule. There are no shadows in this app, only hairlines. */
@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Palette.Line),
    )
}


/**
 * Initials in a circle, tinted from the accent rotation so no two people match.
 *
 * This is the app's only avatar. [colorIndex] is kept for callers that have one;
 * the tint is derived from the initials so it stays stable when a person's stored
 * colour index changes.
 */
@Composable
fun Avatar(
    name: String,
    colorIndex: Int = 0,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    filled: Boolean = false,
) {
    val initials = com.sarim.khata.domain.Text.initials(name)
    val accent = Palette.Accents[(initials.hashCode() and 0x7FFFFFFF) % Palette.Accents.size]
    val scheme = MaterialTheme.colorScheme
    val background = if (filled) scheme.primary else accent
    val foreground = if (filled) scheme.onPrimary else scheme.onPrimaryContainer
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(background)
            .border(0.8.dp, Color.White.copy(alpha = if (Palette.isDark) 0.12f else 0.60f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = foreground,
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.32f).sp,
        )
    }
}

/** A big title with a tracked-out meta line under it and a hairline beneath. */
@Composable
fun ScreenHeader(
    title: String,
    meta: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    onSettings: (() -> Unit)? = null,
) {
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 14.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.displaySmall,
                    color = Palette.Ink,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (actionLabel != null && onAction != null) {
                        Row(
                            modifier = Modifier
                                .height(26.dp)
                                .border(1.dp, Palette.Line, RoundedCornerShape(3.dp))
                                .clickable { onAction() }
                                .padding(horizontal = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonoLabel(uiLabel(actionLabel), color = Palette.Ink)
                        }
                    }
                    if (onSettings != null) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .border(1.dp, Palette.Line, RoundedCornerShape(3.dp))
                                .clickable { onSettings() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = Palette.Ink,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            MonoLabel(uiLabel(meta))
        }
        Hairline()
    }
}

/** A small outlined pill for tags and statuses. */
@Composable
fun Pill(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .border(1.dp, Palette.Line, RoundedCornerShape(3.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 7.dp, vertical = 4.dp),
    ) {
        MonoLabel(text, color = Palette.Ink, size = 8)
    }
}

/** An icon with an optional label, used in rows and headers. */
@Composable
fun IconAction(
    icon: ImageVector,
    label: String?,
    onClick: () -> Unit,
    tint: Color = Palette.Ink,
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable { onClick() }
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(19.dp))
        if (label != null) {
            Spacer(Modifier.width(6.dp))
            MonoLabel(label, color = tint)
        }
    }
}

/** One tappable row inside a sheet. */
data class SheetAction(
    val label: String,
    val hint: String? = null,
    val onClick: () -> Unit,
)

/**
 * The app's only menu: a page slid up over a scrim, actions separated by hairlines.
 * No elevation — it reads as a printed slip.
 */
@Composable
fun InkSheet(
    title: String,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
) {
    // A sheet is the top of the screen: back closes it, not the screen beneath.
    BackHandler(enabled = true) { onDismiss() }
    val scheme = MaterialTheme.colorScheme
    val motion = LocalMotionEnabled.current
    val sheetProgress = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) sheetProgress.animateTo(1f, Motion.alphaSpec(Motion.SHEET_MS, true))
    }
    Box(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .background(scheme.scrim.copy(alpha = 0.32f))
            .clickable(onClick = onDismiss),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(scheme.surfaceContainerLow.copy(alpha = 0.94f))
                .graphicsLayer {
                    alpha = sheetProgress.value
                    translationY = (1f - sheetProgress.value) * 24f
                }
                .clickable(enabled = false) {}
                .padding(bottom = 16.dp),
        ) {
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(top = 12.dp)
                    .size(width = 32.dp, height = 4.dp)
                    .background(
                        scheme.onSurfaceVariant.copy(alpha = 0.4f),
                        RoundedCornerShape(2.dp),
                    ),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceVariant,
                )
            }
            actions.forEach { action ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable {
                            onDismiss()
                            action.onClick()
                        }
                        .padding(horizontal = 24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        action.label,
                        fontSize = 15.sp,
                        color = Palette.Ink,
                        modifier = Modifier.weight(1f),
                    )
                    action.hint?.let { MonoLabel(it, color = Palette.Faint, size = 8) }
                }
            }
        }
    }
}

/**
 * The primary action of a screen, docked where a thumb already is.
 *
 * It floats as a leaf so the page and the list keep showing through it instead of
 * vanishing behind a solid fill. [bottomInset] lifts it clear of anything else
 * docked at the bottom — the tab strip on the tabs, the system bar elsewhere — so
 * it can never sit underneath and become untappable.
 */
@Composable
fun BottomAction(
    label: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    hint: String? = null,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
) {
    val scheme = MaterialTheme.colorScheme
    // The caller's modifier carries the anchor (bottom-end over a list), so it has to
    // land on the outer row; the inner one only shapes the block.
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Row(
            Modifier
                .padding(end = 20.dp, bottom = 16.dp + bottomInset)
                // A touch denser than a list row so the label stays readable while the
                // rows still show through it.
                .leafBlock(
                    tint = if (enabled) scheme.primary else scheme.outline,
                    spine = if (enabled) scheme.primary else scheme.outline,
                    radius = 22.dp,
                    tight = 8.dp,
                    strength = 2.6f,
                )
                .clickable(enabled = enabled) { onClick() }
                .padding(horizontal = 20.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (enabled) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
            Text(
                sentence(label),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            )
        }
    }
}

/** Rounded button: filled for the primary action, tonal for the rest. */
@Composable
fun MonoButton(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    filled: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionEnabled.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (motion && pressed) 0.97f else 1f,
        animationSpec = Motion.alphaSpec(Motion.PRESS_MS, motion),
        label = "button-press",
    )
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .height(40.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(if (filled && enabled) scheme.primary else scheme.surfaceContainerHighest)
            .clickable(
                enabled = enabled,
                interactionSource = interaction,
                indication = null,
            ) { onClick() }
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            sentence(label),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = when {
                !enabled -> scheme.onSurfaceVariant.copy(alpha = 0.5f)
                filled -> scheme.onPrimary
                else -> scheme.onSurface
            },
        )
    }
}

/** The empty state used wherever a list has nothing to show. */
@Composable
fun EmptyNote(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(24.dp)) {
        Text(
            title,
            color = Palette.Ink,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            color = Palette.Muted,
            fontSize = 12.sp,
            lineHeight = 18.sp,
        )
    }
}
