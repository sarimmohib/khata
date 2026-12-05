package com.sarim.khata.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.sarim.khata.data.AppSettings
import com.sarim.khata.data.ThemeMode
import com.sarim.khata.ui.LocalDimens
import com.sarim.khata.ui.LocalMotionEnabled
import com.sarim.khata.ui.dimensFor

/** True when the app should lay out right-to-left. */
val LocalIsRtl = staticCompositionLocalOf { false }

/** Material's own type scale: a light, large title and no tracked-out mono anywhere. */
fun khataTypography(scale: Float = 1f): Typography {
    fun sp(value: Float) = (value * scale).sp
    return Typography().let { base ->
        base.copy(
            displaySmall = TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Normal,
                fontSize = sp(28f),
                letterSpacing = 0.sp,
                lineHeight = sp(36f),
            ),
            headlineMedium = TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Normal,
                fontSize = sp(24f),
                lineHeight = sp(32f),
            ),
            titleLarge = TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Medium,
                fontSize = sp(20f),
                letterSpacing = 0.sp,
            ),
            titleMedium = TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Medium,
                fontSize = sp(16f),
                letterSpacing = 0.1.sp,
            ),
            titleSmall = TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Medium,
                fontSize = sp(14f),
                letterSpacing = 0.1.sp,
            ),
            bodyLarge = TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = sp(15f),
                lineHeight = sp(21f),
            ),
            bodyMedium = TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = sp(14f),
                lineHeight = sp(20f),
            ),
            bodySmall = TextStyle(
                fontFamily = FontFamily.Default,
                fontSize = sp(12f),
                lineHeight = sp(17f),
            ),
        )
    }
}

/** Amounts are monospace so a column of figures lines up and does not jitter. */
val AmountTextStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
)

private fun Context.findActivity(): Activity? = generateSequence(this) {
    (it as? ContextWrapper)?.baseContext
}.filterIsInstance<Activity>().firstOrNull()

/**
 * The theme.
 *
 * The scheme is always the app's own green/blue/teal palette — wallpaper colours are
 * never used, because they can land on purple or indigo and those stay out of this
 * app. [Palette.apply] writes the observable palette the screens read, so a change
 * of light/dark restyles everything without a second set of screens.
 */
@Composable
fun KhataTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val scheme = remember(dark) { khataScheme(dark) }
    Palette.apply(scheme, dark)

    // The window behind the status bar has to match the page, or a pale band shows
    // above a dark screen.
    val window = context.findActivity()?.window
    LaunchedEffect(Palette.Bone) {
        window?.setBackgroundDrawable(ColorDrawable(Palette.Bone.toArgb()))
    }

    // Urdu is written right-to-left; everything in the app mirrors with it.
    val rtl = settings.language == "ur"
    CompositionLocalProvider(
        LocalIsRtl provides rtl,
        LocalMotionEnabled provides !settings.reduceMotion,
        LocalDimens provides dimensFor(settings.density),
        LocalKhataColors provides KhataColors(
            gave = Palette.Gave,
            gaveContainer = Palette.GaveWash,
            took = Palette.Owed,
            tookContainer = Palette.OwedWash,
            settled = Palette.Settled,
            warning = scheme.error,
        ),
        LocalLayoutDirection provides if (rtl) LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = khataTypography(settings.fontScale),
            content = content,
        )
    }
}

private fun androidx.compose.ui.graphics.Color.toArgb(): Int =
    android.graphics.Color.argb(
        (alpha * 255).toInt(),
        (red * 255).toInt(),
        (green * 255).toInt(),
        (blue * 255).toInt(),
    )
