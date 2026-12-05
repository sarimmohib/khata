package com.sarim.khata.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlin.math.abs

/**
 * One hue at every tone the app needs.
 *
 * [degrees] is the angle on the colour wheel. The four tones are generated from it,
 * so a hue is always internally consistent and two hues at the same tone are always
 * equally loud — which is what keeps a twelve-hue palette harmonious instead of
 * having three colours shout over the rest.
 */
data class Hue(
    val degrees: Float,
    val strong: Color,
    val text: Color,
    val wash: Color,
    val deep: Color,
)

/** HSL to colour, so harmony can be specified by hue, saturation and lightness. */
private fun hsl(degrees: Float, saturation: Float, lightness: Float): Color {
    val h = ((degrees % 360f) + 360f) % 360f
    val c = (1f - abs(2f * lightness - 1f)) * saturation
    val x = c * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = lightness - c / 2f
    val (r, g, b) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r + m, g + m, b + m, 1f)
}

/**
 * The twelve hues the app may use.
 *
 * Chosen by colour theory rather than by taste:
 *
 * - **Red (354°) and green (152°) are near-complementary** — 146° apart. They are
 *   the strongest possible pair on the wheel, which is exactly why they carry the
 *   two directions: green for money that is coming to you, red for money you owe.
 * - **The rest fill the wheel between them** in roughly even steps, skipping the
 *   60°–110° band where yellow-green turns olive at the saturation the app uses.
 * - Every hue is generated at the same saturation and lightness per tone, so the
 *   rotation reads as one family.
 */
object Hues {
    const val RED = 354f
    const val ORANGE = 24f
    const val GOLD = 46f
    const val LEAF = 128f
    const val GREEN = 152f
    const val TEAL = 176f
    const val CYAN = 198f
    const val BLUE = 218f
    const val INDIGO = 252f
    const val VIOLET = 278f
    const val MAGENTA = 312f
    const val ROSE = 335f

    /** The rotation, in wheel order, for categories, avatars and charts. */
    val rotation = listOf(RED, ORANGE, GOLD, LEAF, GREEN, TEAL, CYAN, BLUE, INDIGO, VIOLET, MAGENTA, ROSE)

    /**
     * Builds one hue at the tone ladder for the given light or dark mode.
     *
     * The text tone is not a fixed lightness: yellow, gold and green carry far more
     * luminance than red or blue at the same HSL lightness, so a figure would vanish
     * on its own wash for those. The text tone's lightness is therefore solved from
     * the contrast maths until it clears the floor, which keeps every hue equally
     * readable without flattening the wheel into one muddy set.
     */
    fun of(degrees: Float, dark: Boolean): Hue = if (dark) {
        val wash = hsl(degrees, 0.46f, 0.19f)
        Hue(
            degrees = degrees,
            strong = hsl(degrees, 0.78f, 0.64f),
            text = hsl(degrees, 0.82f, lightestClearing(degrees, 0.82f, wash, 4.5f)),
            wash = wash,
            deep = hsl(degrees, 0.52f, 0.29f),
        )
    } else {
        val wash = hsl(degrees, 0.86f, 0.91f)
        // Both tones share one saturation. If they differed, a hue like red could come
        // out marginally *lighter* at the same lightness, and the text would no longer
        // be the darker of the two.
        val saturation = 0.74f
        val strongLightness = darkestClearing(degrees, saturation, wash, 3.0f)
        // Text must clear a higher floor than the strong tone, so it solves darker.
        val textLightness = minOf(
            darkestClearing(degrees, saturation, wash, 4.5f),
            strongLightness - 0.01f,
        )
        Hue(
            degrees = degrees,
            strong = hsl(degrees, saturation, strongLightness),
            text = hsl(degrees, saturation, textLightness),
            wash = wash,
            deep = hsl(degrees, 0.78f, 0.80f),
        )
    }

    /**
     * The darkest HSL lightness at [saturation] whose contrast against [against]
     * reaches [ratio], walking down from the usual starting lightness.
     */
    private fun darkestClearing(degrees: Float, saturation: Float, against: Color, ratio: Float): Float {
        var lightness = 0.42f
        while (lightness > 0.12f) {
            if (contrastRatio(hsl(degrees, saturation, lightness), against) >= ratio) break
            lightness -= 0.01f
        }
        return lightness
    }

    /** The lightest HSL lightness at [saturation] that clears [ratio] against [against]. */
    private fun lightestClearing(degrees: Float, saturation: Float, against: Color, ratio: Float): Float {
        var lightness = 0.70f
        while (lightness < 0.94f) {
            if (contrastRatio(hsl(degrees, saturation, lightness), against) >= ratio) break
            lightness += 0.01f
        }
        return lightness
    }

    /** WCAG contrast ratio between two opaque colours. */
    private fun contrastRatio(a: Color, b: Color): Float {
        fun channel(v: Float): Float =
            if (v <= 0.03928f) v / 12.92f else Math.pow(((v + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        val la = 0.2126f * channel(a.red) + 0.7152f * channel(a.green) + 0.0722f * channel(a.blue)
        val lb = 0.2126f * channel(b.red) + 0.7152f * channel(b.green) + 0.0722f * channel(b.blue)
        val lighter = maxOf(la, lb)
        val darker = minOf(la, lb)
        return (lighter + 0.05f) / (darker + 0.05f)
    }
}

/**
 * The palette, as observable state rather than constants.
 *
 * The whole app reads `Palette.Ink`, `Palette.Paper`, `Palette.Gave` and so on, so
 * it restyles itself when the theme changes without a second set of screens.
 * [apply] is the single writer.
 *
 * ## The harmony
 *
 * The two directions are a near-complementary pair: **green is money coming to
 * you, red is money you owe**. That is the strongest contrast the wheel offers,
 * which suits two things that must never be confused, and it is the convention
 * people already carry in from every other money app.
 *
 * Everything else is drawn from [Hues.rotation] at one saturation and lightness per
 * tone, so a category chip, an avatar and a chart bar are equally loud. Colour is
 * used freely — tinted containers, saturated spines, coloured text — but never
 * arbitrarily: same hue family, same loudness, and the neutrals stay warm so a
 * cream page holds both a green and a red without either looking dirty.
 */
object Palette {

    // ---- Neutrals ----------------------------------------------------------
    // Warm, so the page holds both a green and a red without either going muddy.

    private val BonePaper = Color(0xFFF6F2EA)
    private val PaperPaper = Color(0xFFFDFBF6)
    private val InkPaper = Color(0xFF1A1814)
    private val MutedPaper = Color(0xFF6B6558)
    private val FaintPaper = Color(0xFF9D9686)
    private val LinePaper = Color(0xFFCFC7B4)
    private val WashPaper = Color(0xFFEDE7D9)

    private val BoneNight = Color(0xFF141310)
    private val PaperNight = Color(0xFF1B1A16)
    private val InkNight = Color(0xFFF0EBE0)
    private val MutedNight = Color(0xFFB5AE9E)
    private val FaintNight = Color(0xFF857E6E)

    var isDark by mutableStateOf(false)
        private set

    var isMaterial by mutableStateOf(true)
        private set

    var isExpressive by mutableStateOf(true)
        private set

    var Bone by mutableStateOf(BonePaper)
        private set
    var Paper by mutableStateOf(PaperPaper)
        private set
    var Ink by mutableStateOf(InkPaper)
        private set
    var Muted by mutableStateOf(MutedPaper)
        private set
    var Faint by mutableStateOf(FaintPaper)
        private set
    var Line by mutableStateOf(Color.Transparent)
        private set
    var LineSoft by mutableStateOf(Color.Transparent)
        private set
    var Wash by mutableStateOf(WashPaper)
        private set

    /** Bars and sheets: a shade translucent. */
    var Glass by mutableStateOf(PaperPaper)
        private set

    /** A settled balance: no accent, just ink at reduced weight. */
    var Settled by mutableStateOf(MutedPaper)
        private set

    // ---- The semantic pair -------------------------------------------------

    /** Money that is coming to you: "I gave". */
    var Gave by mutableStateOf(Color(0xFF1E9E6A))
        private set
    var GaveText by mutableStateOf(Color(0xFF126B46))
        private set
    var GaveWash by mutableStateOf(Color(0xFFD9F3E7))
        private set
    var GaveDeep by mutableStateOf(Color(0xFFA9E3C9))
        private set

    /** Money you owe: "I took". Red, so a debt is never mistaken for a credit. */
    var Owed by mutableStateOf(Color(0xFFD42A3C))
        private set
    var OwedText by mutableStateOf(Color(0xFFA11828))
        private set
    var OwedWash by mutableStateOf(Color(0xFFFCE0E2))
        private set
    var OwedDeep by mutableStateOf(Color(0xFFF6B4BA))
        private set

    // ---- Kept names, now pointing at the same family ------------------------

    /** Green: the "I gave" accent. */
    var Green by mutableStateOf(Color(0xFF1E9E6A))
        private set
    var GreenWash by mutableStateOf(Color(0xFFD9F3E7))
        private set

    /** Blue: a hue from the rotation, used where nothing is owed either way. */
    var Blue by mutableStateOf(Color(0xFF2F7DD8))
        private set
    var BlueWash by mutableStateOf(Color(0xFFDCEBFC))
        private set

    /** Amber: attention, overdue, and anything waiting on you. */
    var Amber by mutableStateOf(Color(0xFFD98A16))
        private set
    var AmberWash by mutableStateOf(Color(0xFFFBEBCB))
        private set

    /** Violet: settlements and anything that is not a plain entry. */
    var Violet by mutableStateOf(Color(0xFF8B4FD9))
        private set
    var VioletWash by mutableStateOf(Color(0xFFEADDFC))
        private set

    /** Teal: neutral information, totals, structure. */
    var Teal by mutableStateOf(Color(0xFF1795A0))
        private set
    var TealWash by mutableStateOf(Color(0xFFD2F0F2))
        private set

    // ---- The rotation ------------------------------------------------------

    /** Every hue at every tone, so a screen can pick one and stay consistent. */
    var All by mutableStateOf<List<Hue>>(emptyList())
        private set

    /** Container tints in wheel order, for neutral blocks that still need colour. */
    var Accents by mutableStateOf<List<Color>>(emptyList())
        private set

    /** Saturated tones in wheel order, for dots, spines and chart bars. */
    var Strong by mutableStateOf<List<Color>>(emptyList())
        private set

    /** Text tones in wheel order, readable on the matching wash. */
    var OnAccents by mutableStateOf<List<Color>>(emptyList())
        private set

    fun apply(scheme: ColorScheme, dark: Boolean) {
        if (isDark != dark) isDark = dark
        if (!isMaterial) isMaterial = true
        if (!isExpressive) isExpressive = true

        val bone = if (dark) BoneNight else BonePaper
        if (Bone != bone) Bone = bone
        val paper = if (dark) PaperNight else PaperPaper
        if (Paper != paper) Paper = paper
        val ink = if (dark) InkNight else InkPaper
        if (Ink != ink) Ink = ink
        val muted = if (dark) MutedNight else MutedPaper
        if (Muted != muted) Muted = muted
        val faint = if (dark) FaintNight else FaintPaper
        if (Faint != faint) Faint = faint
        if (Line != Color.Transparent) Line = Color.Transparent
        if (LineSoft != Color.Transparent) LineSoft = Color.Transparent

        val wash = if (dark) Color(0xFF26241E) else WashPaper
        if (Wash != wash) Wash = wash
        val glass = paper.copy(alpha = 0.82f)
        if (Glass != glass) Glass = glass
        val settled = muted
        if (Settled != settled) Settled = settled

        val hues = Hues.rotation.map { Hues.of(it, dark) }
        if (All != hues) All = hues
        val accents = hues.map { it.wash }
        if (Accents != accents) Accents = accents
        val strong = hues.map { it.strong }
        if (Strong != strong) Strong = strong
        val onAccents = hues.map { it.text }
        if (OnAccents != onAccents) OnAccents = onAccents

        // The semantic pair is named, so it is set explicitly rather than looked up.
        val gave = Hues.of(Hues.GREEN, dark)
        if (Gave != gave.strong) Gave = gave.strong
        if (GaveText != gave.text) GaveText = gave.text
        if (GaveWash != gave.wash) GaveWash = gave.wash
        if (GaveDeep != gave.deep) GaveDeep = gave.deep
        if (Green != gave.strong) Green = gave.strong
        if (GreenWash != gave.wash) GreenWash = gave.wash

        val owed = Hues.of(Hues.RED, dark)
        if (Owed != owed.strong) Owed = owed.strong
        if (OwedText != owed.text) OwedText = owed.text
        if (OwedWash != owed.wash) OwedWash = owed.wash
        if (OwedDeep != owed.deep) OwedDeep = owed.deep

        val blue = Hues.of(Hues.BLUE, dark)
        if (Blue != blue.strong) Blue = blue.strong
        if (BlueWash != blue.wash) BlueWash = blue.wash

        val amber = Hues.of(Hues.GOLD, dark)
        if (Amber != amber.strong) Amber = amber.strong
        if (AmberWash != amber.wash) AmberWash = amber.wash

        val violet = Hues.of(Hues.VIOLET, dark)
        if (Violet != violet.strong) Violet = violet.strong
        if (VioletWash != violet.wash) VioletWash = violet.wash

        val teal = Hues.of(Hues.TEAL, dark)
        if (Teal != teal.strong) Teal = teal.strong
        if (TealWash != teal.wash) TealWash = teal.wash
    }

    /** The hue for a wheel index, wrapping so any index is valid. */
    fun hue(index: Int): Hue {
        if (All.isEmpty()) return Hues.of(Hues.TEAL, isDark)
        return All[((index % All.size) + All.size) % All.size]
    }
}

/**
 * The scheme handed to Material.
 *
 * Primary is the green, tertiary the red, so Material's own buttons and switches
 * already speak the app's two directions. Secondary is a teal that sits between
 * them on the wheel and keeps neutral controls from looking like either.
 */
fun khataScheme(dark: Boolean): ColorScheme {
    val gave = Hues.of(Hues.GREEN, dark)
    val owed = Hues.of(Hues.RED, dark)
    val teal = Hues.of(Hues.TEAL, dark)
    val violet = Hues.of(Hues.VIOLET, dark)
    return if (dark) {
        darkColorScheme(
            primary = gave.strong,
            onPrimary = Color(0xFF00281A),
            primaryContainer = gave.wash,
            onPrimaryContainer = gave.text,
            secondary = teal.strong,
            onSecondary = Color(0xFF00272B),
            secondaryContainer = teal.wash,
            onSecondaryContainer = teal.text,
            tertiary = owed.strong,
            onTertiary = Color(0xFF3A0008),
            tertiaryContainer = owed.wash,
            onTertiaryContainer = owed.text,
            background = Color(0xFF141310),
            onBackground = Color(0xFFF0EBE0),
            surface = Color(0xFF1B1A16),
            onSurface = Color(0xFFF0EBE0),
            surfaceVariant = Color(0xFF3A372F),
            onSurfaceVariant = Color(0xFFB5AE9E),
            outline = Color(0xFF857E6E),
            outlineVariant = Color(0xFF3A372F),
            error = owed.strong,
            onError = Color(0xFF3A0008),
            errorContainer = owed.wash,
            onErrorContainer = owed.text,
        )
    } else {
        lightColorScheme(
            primary = gave.strong,
            onPrimary = Color.White,
            primaryContainer = gave.wash,
            onPrimaryContainer = gave.text,
            secondary = teal.strong,
            onSecondary = Color.White,
            secondaryContainer = teal.wash,
            onSecondaryContainer = teal.text,
            tertiary = owed.strong,
            onTertiary = Color.White,
            tertiaryContainer = owed.wash,
            onTertiaryContainer = owed.text,
            background = Color(0xFFF6F2EA),
            onBackground = Color(0xFF1A1814),
            surface = Color(0xFFFDFBF6),
            onSurface = Color(0xFF1A1814),
            surfaceVariant = Color(0xFFEDE7D9),
            onSurfaceVariant = Color(0xFF6B6558),
            outline = Color(0xFF9D9686),
            outlineVariant = Color(0xFFCFC7B4),
            error = owed.strong,
            onError = Color.White,
            errorContainer = owed.wash,
            onErrorContainer = owed.text,
        )
    }
}

/** Per-person avatar tints, drawn from the accent rotation. */
object PersonColors {
    fun of(index: Int): Color = Palette.hue(index).strong
    val count: Int get() = Hues.rotation.size
}
