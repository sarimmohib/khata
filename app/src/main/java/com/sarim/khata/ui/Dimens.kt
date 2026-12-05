package com.sarim.khata.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sarim.khata.data.Density

/**
 * Spacing and sizes in one place so every screen lines up.
 *
 * The look uses a single scale; the density setting only tightens it, it never
 * changes the shape language.
 */
@Immutable
data class Dimens(
    val spaceXs: Dp = 4.dp,
    val spaceSm: Dp = 8.dp,
    val spaceMd: Dp = 12.dp,
    val spaceLg: Dp = 16.dp,
    val spaceXl: Dp = 24.dp,
    val rowHeight: Dp = 72.dp,
    val corner: Dp = 20.dp,
    val cornerLarge: Dp = 24.dp,
    val listBottomPadding: Dp = 96.dp,
)

val ComfortableDimens = Dimens()
val CompactDimens = Dimens(
    spaceXs = 2.dp,
    spaceSm = 6.dp,
    spaceMd = 10.dp,
    spaceLg = 12.dp,
    spaceXl = 20.dp,
    rowHeight = 64.dp,
    corner = 18.dp,
    cornerLarge = 22.dp,
    listBottomPadding = 88.dp,
)

fun dimensFor(density: Density): Dimens = when (density) {
    Density.COMFORTABLE -> ComfortableDimens
    Density.COMPACT -> CompactDimens
}

val LocalDimens = staticCompositionLocalOf { ComfortableDimens }

/** The minimum touch target. Nothing interactive is ever smaller than this. */
val MinTouchTarget: Dp = 48.dp

@Composable
fun dimens(): Dimens = LocalDimens.current
