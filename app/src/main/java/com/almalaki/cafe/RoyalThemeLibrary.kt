package com.almalaki.cafe

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource

object BrandColors {
    val Gold = Color(0xFFD4AF37)
    val Ivory = Color(0xFFFFFFF0)
    val White = Color(0xFFFFFFFF)
    val Emerald = Color(0xFF50C878)
    val DarkGreen = Color(0xFF1B5E20)
    val Turquoise = Color(0xFF40E0D0)
    val Teal = Color(0xFF00B5B8)
    val LightBlue = Color(0xFF87CEEB)
    val DarkBlue = Color(0xFF1A237E)
    val Purple = Color(0xFF7B1FA2)
    val Red = Color(0xFFD32F2F)
    val Black = Color(0xFF121212)
    val Gray = Color(0xFF808080)
    val Silver = Color(0xFFC0C0C0)
}

data class AppPalette(
    val id: String, val name: String,
    val primary: Color, val onPrimary: Color,
    val secondary: Color, val onSecondary: Color,
    val background: Color, val surface: Color, val onSurface: Color,
    val iconTint: Color, val accent: Color,
)

sealed class AppBackground {
    abstract val id: String
    abstract val name: String
    data class Solid(override val id: String, override val name: String, val color: Color) : AppBackground()
    data class Gradient(override val id: String, override val name: String, val colors: List<Color>) : AppBackground()
    data class Image(override val id: String, override val name: String, val resId: Int) : AppBackground()
}

data class AppTheme(val palette: AppPalette, val background: AppBackground, val isDark: Boolean = false)

object ThemeLibrary {
    val palettes: List<AppPalette> = with(BrandColors) {
        listOf(
            AppPalette("gold_ivory", "ذهبي وعاجي", Gold, Black, Turquoise, Black, Ivory, White, Black, Black, Gold),
            AppPalette("turquoise_emerald", "تركواز وزمردي", Turquoise, Black, Emerald, Black, Ivory, White, Black, Teal, Emerald),
            AppPalette("purple_gold", "أرجواني وذهبي", Purple, White, Gold, Black, Ivory, White, Black, Purple, Gold),
            AppPalette("red_white", "أحمر وأبيض", Red, White, Silver, Black, White, White, Black, Red, Silver),
            AppPalette("green_teal", "أخضر غامق وفيروزي", DarkGreen, White, Teal, White, White, White, Black, DarkGreen, LightBlue),
            AppPalette("blue_light", "أزرق فاتح وداكن", DarkBlue, White, LightBlue, Black, White, Ivory, Black, DarkBlue, LightBlue),
            AppPalette("silver_gray", "فضي ورمادي", Gray, White, Silver, Black, White, White, Black, Gray, Silver),
            AppPalette("night_gold", "ليلي ذهبي", Gold, Black, Silver, Black, Black, DarkBlue, White, Gold, Turquoise),
        )
    }
    val backgrounds: List<AppBackground> = with(BrandColors) {
        listOf(
            AppBackground.Solid("plain", "أبيض", White),
            AppBackground.Solid("ivory", "عاجي", Ivory),
            AppBackground.Gradient("dawn", "الفجر", listOf(Ivory, Gold)),
            AppBackground.Gradient("sea", "البحر", listOf(LightBlue, Turquoise)),
            AppBackground.Gradient("forest", "الغابة", listOf(Emerald, DarkGreen)),
            AppBackground.Gradient("night", "الليل", listOf(Black, DarkBlue)),
            AppBackground.Gradient("steel", "الفولاذ", listOf(Silver, Gray)),
            AppBackground.Image("pattern1", "نقش", R.drawable.bg_pattern1),
            AppBackground.Image("r1", "الخلفية 1", R.drawable.r1),
            AppBackground.Image("r2", "الخلفية 2", R.drawable.r2),
            AppBackground.Image("r3", "الخلفية 3", R.drawable.r3),
            AppBackground.Image("r4", "الخلفية 4", R.drawable.r4),
            AppBackground.Image("r5", "الخلفية 5", R.drawable.r5),
            AppBackground.Image("r6", "الخلفية 6", R.drawable.r6),
            AppBackground.Image("r7", "الخلفية 7", R.drawable.r7),
            AppBackground.Image("r8", "الخلفية 8", R.drawable.r8),
            AppBackground.Image("r9", "الخلفية 9", R.drawable.r9),
            AppBackground.Image("r10", "الخلفية 10", R.drawable.r10),
            AppBackground.Image("r11", "الخلفية 11", R.drawable.r11),
            AppBackground.Image("r12", "الخلفية 12", R.drawable.r12),
            AppBackground.Image("r13", "الخلفية 13", R.drawable.r13),
            AppBackground.Image("r14", "الخلفية 14", R.drawable.r14),
            AppBackground.Image("r15", "الخلفية 15", R.drawable.r15),
            AppBackground.Image("r16", "الخلفية 16", R.drawable.r16),
            AppBackground.Image("r17", "الخلفية 17", R.drawable.r17),
            AppBackground.Image("r18", "الخلفية 18", R.drawable.r18),
            AppBackground.Image("r19", "الخلفية 19", R.drawable.r19),
        )
    }
    val themes: List<AppTheme> = listOf(
        AppTheme(palettes[0], backgrounds[1]),
        AppTheme(palettes[1], backgrounds[3]),
        AppTheme(palettes[2], backgrounds[1]),
        AppTheme(palettes[3], backgrounds[0]),
        AppTheme(palettes[4], backgrounds[4]),
        AppTheme(palettes[5], backgrounds[0]),
        AppTheme(palettes[6], backgrounds[6]),
        AppTheme(palettes[7], backgrounds[5], true),
    )
    fun paletteById(id: String) = palettes.firstOrNull { it.id == id } ?: palettes.first()
    fun backgroundById(id: String) = backgrounds.firstOrNull { it.id == id } ?: backgrounds.first()
}

fun AppTheme.toColorScheme(): ColorScheme {
    val p = palette
    return if (isDark) darkColorScheme(
        primary = p.primary, onPrimary = p.onPrimary, secondary = p.secondary, onSecondary = p.onSecondary,
        background = p.background, surface = p.surface, onSurface = p.onSurface, onBackground = p.onSurface,
    ) else lightColorScheme(
        primary = p.primary, onPrimary = p.onPrimary, secondary = p.secondary, onSecondary = p.onSecondary,
        background = p.background, surface = p.surface, onSurface = p.onSurface, onBackground = p.onSurface,
    )
}

private fun Color.toThemeArgb(): Int = android.graphics.Color.argb(
    (alpha * 255).toInt(), (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt()
)

fun RoyalAppearanceSettings.applyLibraryTheme(theme: AppTheme): RoyalAppearanceSettings {
    val bg = theme.background
    return when (bg) {
        is AppBackground.Solid -> copy(
            paletteId = theme.palette.id, backgroundLibraryId = bg.id, backgroundMode = "library_solid",
            backgroundStart = bg.color.toThemeArgb(), backgroundEnd = bg.color.toThemeArgb(), isDarkTheme = theme.isDark,
            cardColor = theme.palette.surface.toThemeArgb(), textColor = theme.palette.onSurface.toThemeArgb(),
            buttonColor = theme.palette.primary.toThemeArgb(), borderColor = theme.palette.accent.toThemeArgb(),
            iconColor = theme.palette.iconTint.toThemeArgb(),
            searchFollowsTheme = true,
        )
        is AppBackground.Gradient -> copy(
            paletteId = theme.palette.id, backgroundLibraryId = bg.id, backgroundMode = "library_gradient",
            backgroundStart = bg.colors.first().toThemeArgb(), backgroundEnd = bg.colors.last().toThemeArgb(), isDarkTheme = theme.isDark,
            cardColor = theme.palette.surface.toThemeArgb(), textColor = theme.palette.onSurface.toThemeArgb(),
            buttonColor = theme.palette.primary.toThemeArgb(), borderColor = theme.palette.accent.toThemeArgb(),
            iconColor = theme.palette.iconTint.toThemeArgb(),
            searchFollowsTheme = true,
        )
        is AppBackground.Image -> copy(
            paletteId = theme.palette.id, backgroundLibraryId = bg.id, backgroundMode = "library_image",
            isDarkTheme = theme.isDark,
            cardColor = theme.palette.surface.toThemeArgb(), textColor = theme.palette.onSurface.toThemeArgb(),
            buttonColor = theme.palette.primary.toThemeArgb(), borderColor = theme.palette.accent.toThemeArgb(),
            iconColor = theme.palette.iconTint.toThemeArgb(),
            searchFollowsTheme = true,
        )
    }
}

fun RoyalAppearanceSettings.toLibraryTheme(): AppTheme {
    val palette = ThemeLibrary.paletteById(paletteId)
    val background = when (val saved = ThemeLibrary.backgroundById(backgroundLibraryId)) {
        is AppBackground.Solid -> saved.copy(color = Color(backgroundStart))
        is AppBackground.Gradient -> saved.copy(colors = listOf(Color(backgroundStart), Color(backgroundEnd)))
        is AppBackground.Image -> saved
    }
    return AppTheme(palette, background, isDarkTheme)
}

fun RoyalAppearanceSettings.applyLibraryPalette(palette: AppPalette): RoyalAppearanceSettings = copy(
    paletteId = palette.id,
    cardColor = palette.surface.toThemeArgb(),
    textColor = palette.onSurface.toThemeArgb(),
    buttonColor = palette.primary.toThemeArgb(),
    borderColor = palette.accent.toThemeArgb(),
    iconColor = palette.iconTint.toThemeArgb(),
    isDarkTheme = palette.id == "night_gold",
    searchFollowsTheme = true,
)

fun RoyalAppearanceSettings.applyLibraryBackground(background: AppBackground): RoyalAppearanceSettings = when (background) {
    is AppBackground.Solid -> copy(
        backgroundLibraryId = background.id,
        backgroundMode = "library_solid",
        backgroundStart = background.color.toThemeArgb(),
        backgroundEnd = background.color.toThemeArgb(),
    )
    is AppBackground.Gradient -> copy(
        backgroundLibraryId = background.id,
        backgroundMode = "library_gradient",
        backgroundStart = background.colors.first().toThemeArgb(),
        backgroundEnd = background.colors.last().toThemeArgb(),
    )
    is AppBackground.Image -> copy(
        backgroundLibraryId = background.id,
        backgroundMode = "library_image",
    )
}

@Composable
fun ThemedIcon(
    resId: Int,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color? = null,
) {
    val appearance = LocalRoyalAppearanceSettings.current
    Icon(
        painter = painterResource(id = resId),
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint ?: Color(appearance.iconColor),
    )
}
