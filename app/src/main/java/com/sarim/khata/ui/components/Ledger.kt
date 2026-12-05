package com.sarim.khata.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sarim.khata.domain.Categories
import com.sarim.khata.domain.Direction
import com.sarim.khata.domain.Money
import com.sarim.khata.ui.theme.AmountTextStyle
import com.sarim.khata.ui.theme.Hue
import com.sarim.khata.ui.theme.Hues
import com.sarim.khata.ui.theme.Palette
import kotlin.math.roundToInt

/**
 * Khata's own surface language.
 *
 * A khata is a page with two columns and a margin, so every block in this app is a
 * **leaf**: tight on the margin side, soft on the outer side, with a coloured spine
 * down the margin that says which way the money moved. The texture is horizontal
 * ledger rules rather than a weave.
 *
 * The principles are the ones the rest of the family follows — translucent, depth
 * from texture rather than gradient, a lit edge — but the shapes and the texture
 * belong to this app alone.
 */
private val ruleBrushes = HashMap<Long, ShaderBrush>()

/** One horizontal rule per tile, repeated: ledger paper. */
private fun ruleBrush(stepPx: Int, color: Color): ShaderBrush {
    val key = (stepPx.toLong() shl 32) or (color.toArgb().toLong() and 0xFFFFFFFFL)
    return ruleBrushes.getOrPut(key) {
        val tile = ImageBitmap(stepPx, stepPx)
        val paint = Paint()
        paint.color = color
        paint.strokeWidth = 1f
        val canvas = Canvas(tile)
        val mid = stepPx / 2f
        canvas.drawLine(Offset(0f, mid), Offset(stepPx.toFloat(), mid), paint)
        ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    }
}

/**
 * The leaf block: a ruled, translucent surface with a spine on the margin side.
 *
 * [spine] carries the meaning — green for "I gave", blue for "I took", faint for
 * settled — so the direction of every row is readable before a single word is.
 *
 * [gloss] adds a single specular highlight across the top edge and a soft caustic
 * pool in the lower corner. Both are drawn, not gradient-filled: the look stays
 * flat in palette while the surface reads as glass.
 */
fun Modifier.leafBlock(
    tint: Color,
    spine: Color,
    radius: Dp = 22.dp,
    tight: Dp = 6.dp,
    strength: Float = 1f,
    ruled: Boolean = true,
    spineWidth: Dp = 4.dp,
    gloss: Boolean = true,
): Modifier {
    val shape = RoundedCornerShape(
        topStart = tight,
        bottomStart = tight,
        topEnd = radius,
        bottomEnd = radius,
    )
    val alpha = ((if (Palette.isDark) 0.28f else 0.26f) * strength).coerceAtMost(0.9f)
    val rule = Color.White.copy(alpha = if (Palette.isDark) 0.05f else 0.30f)
    val dark = Palette.isDark
    return this
        .clip(shape)
        .background(tint.copy(alpha = alpha))
        .then(
            if (ruled) {
                Modifier.drawWithCache {
                    val brush = ruleBrush(8.dp.toPx().roundToInt().coerceAtLeast(2), rule)
                    onDrawBehind { drawRect(brush) }
                }
            } else {
                Modifier
            },
        )
        .border(
            0.8.dp,
            Color.White.copy(alpha = if (dark) 0.12f else 0.60f),
            shape,
        )
        .drawWithContent {
            drawContent()

            // The spine sits on the margin side, which mirrors with the layout.
            val w = spineWidth.toPx()
            val x = if (layoutDirection == LayoutDirection.Ltr) 0f else size.width - w
            drawRect(spine, topLeft = Offset(x, 0f), size = Size(w, size.height))

            if (gloss) {
                // A specular line just inside the top edge: light catching the lip of
                // the glass. Drawn as a thin band, not a fade, so it stays crisp.
                val lip = 1.5.dp.toPx()
                drawRect(
                    Color.White.copy(alpha = if (dark) 0.10f else 0.55f),
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, lip),
                )

                // A second, fainter reflection down the outer edge, where the curve is.
                val edge = 1.dp.toPx()
                val edgeX = if (layoutDirection == LayoutDirection.Ltr) {
                    size.width - edge
                } else {
                    0f
                }
                drawRect(
                    Color.White.copy(alpha = if (dark) 0.06f else 0.28f),
                    topLeft = Offset(edgeX, lip),
                    size = Size(edge, size.height - lip),
                )

                // A caustic pool in the lower outer corner: light gathered inside the
                // block, the way it pools in a thick pane. Radial, so it has no hard
                // edge, and very low alpha so it never reads as a gradient fill.
                val poolRadius = minOf(size.width, size.height) * 0.55f
                val poolCenter = if (layoutDirection == LayoutDirection.Ltr) {
                    Offset(size.width - poolRadius * 0.35f, size.height - poolRadius * 0.35f)
                } else {
                    Offset(poolRadius * 0.35f, size.height - poolRadius * 0.35f)
                }
                drawCircle(
                    brush = androidx.compose.ui.graphics.Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (dark) 0.07f else 0.22f),
                            Color.White.copy(alpha = 0f),
                        ),
                        center = poolCenter,
                        radius = poolRadius,
                    ),
                    radius = poolRadius,
                    center = poolCenter,
                )
            }
        }
}

/** The spine colour for a direction, or a faint one when there is nothing owed. */
@Composable
fun spineFor(direction: Direction?): Color = when (direction) {
    Direction.GAVE -> Palette.Gave
    Direction.TOOK -> Palette.Owed
    null -> Palette.Faint
}

/** The container tint for a direction. */
@Composable
fun washFor(direction: Direction?): Color = when (direction) {
    Direction.GAVE -> Palette.GaveWash
    Direction.TOOK -> Palette.OwedWash
    null -> Palette.Wash
}

/** The text colour for a direction: readable on that direction's wash. */
@Composable
fun textFor(direction: Direction?): Color = when (direction) {
    Direction.GAVE -> Palette.GaveText
    Direction.TOOK -> Palette.OwedText
    null -> Palette.Muted
}

/** The saturated tone for a direction, for figures and charts. */
@Composable
fun strongFor(direction: Direction?): Color = when (direction) {
    Direction.GAVE -> Palette.Gave
    Direction.TOOK -> Palette.Owed
    null -> Palette.Muted
}

/**
 * The hue for a category, so a category chip, a chart bar and a row tint all agree.
 * Every tone comes from the same generator, which is what keeps twelve hues reading
 * as one family.
 */
@Composable
fun categoryHue(key: String): Hue = Hues.of(Categories.hueFor(key), Palette.isDark)

/**
 * How much the tint of a card should be pushed, from how much is owed.
 *
 * A small balance should whisper and a large one should be plain to see, so the
 * card's colour strength scales with the amount relative to the biggest balance on
 * screen. The result is clamped so nothing turns into a solid block.
 */
fun tintStrength(amount: Long, largest: Long): Float {
    if (largest <= 0L || amount <= 0L) return 0.8f
    val ratio = (amount.toDouble() / largest.toDouble()).coerceIn(0.0, 1.0)
    return (0.8f + ratio.toFloat() * 2.0f).coerceIn(0.8f, 2.8f)
}

/**
 * A short phrase for a balance, used on the card and in the share card.
 *
 * It says who owes whom in words, because a signed number alone is easy to
 * misread when you are in a hurry.
 */
fun balancePhrase(balance: Long): String = when {
    balance > 0L -> "owes you"
    balance < 0L -> "you owe them"
    else -> "settled"
}

/**
 * The app's signature header: the page's two columns, side by side, split by a
 * rule, with the net balance written underneath.
 *
 * Nothing else in the family has this. It is the one screen you could screenshot
 * and know was Khata.
 */
@Composable
fun TwoColumnHead(
    gave: Long,
    took: Long,
    net: Long,
    symbol: String,
    hide: Boolean,
    meta: String,
    modifier: Modifier = Modifier,
    gaveLabel: String = "I GAVE",
    tookLabel: String = "I TOOK",
    trailing: @Composable (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .leafBlock(
                tint = scheme.primaryContainer,
                spine = when {
                    net > 0L -> Palette.Gave
                    net < 0L -> Palette.Owed
                    else -> Palette.Faint
                },
                radius = 26.dp,
                tight = 6.dp,
                strength = 1.6f,
            )
            .padding(start = 24.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            MonoLabel(meta, color = Palette.Muted, size = 8)
            trailing?.invoke()
        }
        Spacer(Modifier.height(14.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                MonoLabel(gaveLabel, color = Palette.Muted, size = 8)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (hide) "••••" else Money.toCompact(gave),
                    style = AmountTextStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Medium),
                    color = Palette.Gave,
                )
            }
            // The page rule between the two columns.
            Box(
                Modifier
                    .width(1.dp)
                    .height(46.dp)
                    .background(Palette.Faint.copy(alpha = 0.45f))
            )
            Spacer(Modifier.width(18.dp))
            Column(Modifier.weight(1f)) {
                MonoLabel(tookLabel, color = Palette.Muted, size = 8)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (hide) "••••" else Money.toCompact(took),
                    style = AmountTextStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.Medium),
                    color = Palette.Owed,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Hairline(Modifier.background(Palette.Faint.copy(alpha = 0.35f)))
        Spacer(Modifier.height(12.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            MonoLabel(
                text = when {
                    net > 0L -> "THEY OWE YOU"
                    net < 0L -> "YOU OWE THEM"
                    else -> "ALL SETTLED"
                },
                color = Palette.Muted,
                size = 8,
            )
            Text(
                text = if (hide) "$symbol ••••" else "$symbol ${Money.toGrouped(kotlin.math.abs(net))}",
                style = AmountTextStyle.copy(fontSize = 20.sp, fontWeight = FontWeight.Medium),
                color = when {
                    net > 0L -> Palette.Gave
                    net < 0L -> Palette.Owed
                    else -> Palette.Settled
                },
            )
        }
    }
}

/**
 * An amount in its own right-aligned column.
 *
 * Every figure in a ledger should line up, so this holds a minimum width and uses
 * tabular monospace. The arrow and the sign are always there, so colour is never
 * the only thing saying which way the money went.
 */
@Composable
fun AmountColumn(
    minor: Long,
    symbol: String,
    direction: Direction?,
    modifier: Modifier = Modifier,
    hide: Boolean = false,
    size: Float = 15f,
    showSign: Boolean = true,
    minWidth: Dp = 104.dp,
) {
    var revealed by remember { mutableStateOf(false) }
    val shown = !hide || revealed
    val color = when (direction) {
        Direction.GAVE -> Palette.Gave
        Direction.TOOK -> Palette.Owed
        null -> Palette.Ink
    }
    val prefix = when {
        !showSign || direction == null -> ""
        direction == Direction.GAVE -> "+"
        else -> "−"
    }
    val text = if (shown) "$prefix$symbol ${Money.toGrouped(minor)}" else "$prefix$symbol ••••"
    val description = if (shown) {
        buildString {
            append(
                when (direction) {
                    Direction.GAVE -> "I gave "
                    Direction.TOOK -> "I took "
                    null -> ""
                }
            )
            append("$symbol ${Money.toGrouped(minor)}")
        }
    } else {
        "Amount hidden, tap to show"
    }

    Row(
        modifier = modifier
            .widthIn(min = minWidth)
            .then(if (hide) Modifier.clickable { revealed = !revealed } else Modifier)
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (direction != null && shown) {
            Icon(
                imageVector = if (direction == Direction.GAVE) {
                    Icons.Outlined.ArrowUpward
                } else {
                    Icons.Outlined.ArrowDownward
                },
                contentDescription = null,
                tint = color,
                modifier = Modifier.size((size * 0.85f).dp),
            )
            Spacer(Modifier.width(3.dp))
        }
        Text(
            text = text,
            style = AmountTextStyle.copy(fontSize = size.sp, fontWeight = FontWeight.Medium),
            color = color,
            textAlign = TextAlign.End,
            maxLines = 1,
        )
    }
}

/**
 * The stamp that goes on a settled balance.
 *
 * A settled account is not the same as an empty one: it was owed and then paid.
 * The stamp says so, the way a paid bill gets stamped.
 */
@Composable
fun SettledStamp(
    modifier: Modifier = Modifier,
    text: String = "SETTLED",
) {
    Box(
        modifier
            .rotate(-6f)
            .border(1.dp, Palette.Faint, RoundedCornerShape(3.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        MonoLabel(text, color = Palette.Faint, size = 8)
    }
}

/** A vertical rule, used to split columns the way a ledger page does. */
@Composable
fun ColumnRule(height: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier
            .width(1.dp)
            .height(height)
            .background(Palette.Faint.copy(alpha = 0.45f))
    )
}

/** Small style helper so callers do not repeat the text style construction. */
fun amountStyle(size: Float, weight: FontWeight = FontWeight.Medium): TextStyle =
    AmountTextStyle.copy(fontSize = size.sp, fontWeight = weight)