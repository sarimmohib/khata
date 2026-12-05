package com.sarim.khata.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Semantic colours the Material scheme has no slot for.
 *
 * They follow the palette, so they change with light and dark without a second set
 * of screens. "I gave" and "I took" are never distinguished by colour alone: every
 * amount also carries an arrow and a sign.
 */
@Immutable
data class KhataColors(
    val gave: Color,
    val gaveContainer: Color,
    val took: Color,
    val tookContainer: Color,
    val settled: Color,
    val warning: Color,
)

val LocalKhataColors = staticCompositionLocalOf {
    KhataColors(
        gave = Palette.Gave,
        gaveContainer = Palette.GaveWash,
        took = Palette.Owed,
        tookContainer = Palette.OwedWash,
        settled = Palette.Settled,
        warning = Palette.Owed,
    )
}
