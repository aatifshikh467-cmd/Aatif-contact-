package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

enum class AppThemeId(val displayName: String, val darkTheme: Boolean, val previewPrimary: Color, val previewBg: Color, val previewAccent: Color) {
    MIDNIGHT_NAVY("Midnight Navy", true, Emerald500, MidnightNavy900, SoftCyan400),
    EMERALD_PREMIUM("Emerald Premium", true, Emerald400, EmeraldDeepBg, ChampagneGold),
    OCEAN_BLUE("Ocean Blue", true, OceanAccent, OceanDeepBg, SoftCyan300),
    ROYAL_PURPLE("Royal Purple", true, RoyalAccent, RoyalDeepBg, SoftCyan400),
    SUNSET_GOLD("Sunset Gold", true, SunsetAccent, SunsetDeepBg, SunsetSecondary),
    AMOLED_BLACK("AMOLED Black", true, Emerald500, Color.Black, SoftCyan400),
    CLASSIC_LIGHT("Classic Light", false, Color(0xFF047857), LightCanvas, Color(0xFF0284C7)),
    MINIMAL_GREY("Minimal Grey", true, Color(0xFF5EEAD4), GreyCanvasDark, Color(0xFF94A3B8))
}

enum class AccentPreset(val displayName: String, val color: Color) {
    EMERALD("Emerald", Emerald500),
    CYAN("Soft Cyan", SoftCyan400),
    GOLD("Champagne Gold", ChampagneGold),
    OCEAN("Ocean", OceanAccent),
    VIOLET("Royal Violet", RoyalAccent),
    SUNSET("Amber", SunsetAccent)
}

enum class ChatWallpaperId(val displayName: String) {
    NAVY_LATTICE("Midnight Lattice"),
    SOLID("Minimal Solid"),
    AMBIENT_GLOW("Ambient Gradient"),
    SUBTLE_GRID("Subtle Grid")
}

enum class BubbleStyle(val displayName: String) {
    ROUNDED("Rounded"),
    CLASSIC("Tailored"),
    PILL("Soft Pill")
}

enum class FontScaleOption(val displayName: String, val multiplier: Float) {
    SMALL("Compact", 0.90f),
    MEDIUM("Standard", 1.00f),
    LARGE("Large", 1.12f),
    XL("Extra Large", 1.24f)
}

@Immutable
data class AatifExtras(
    val goldAccent: Color = ChampagneGold,
    val softCyan: Color = SoftCyan400,
    val bubbleOutgoing: Color = Color(0xFF0B4F3E),
    val bubbleIncoming: Color = MidnightNavy800,
    val bubbleOnOutgoing: Color = Color(0xFFECFDF5),
    val bubbleOnIncoming: Color = Color(0xFFE2E8F0),
    val statusOnline: Color = Emerald400,
    val statusOffline: Color = Color(0xFF64748B),
    val statusBle: Color = SoftCyan400,
    val cardStroke: Color = Color(0xFF1F3557),
    val darkSurface: Boolean = true,
    val bubbleStyle: BubbleStyle = BubbleStyle.ROUNDED,
    val wallpaperId: ChatWallpaperId = ChatWallpaperId.NAVY_LATTICE
)

@Immutable
data class ThemeConfig(
    val themeId: AppThemeId = AppThemeId.MIDNIGHT_NAVY,
    val accentOverride: AccentPreset? = null,
    val amoledOverride: Boolean = false,
    val wallpaperId: ChatWallpaperId = ChatWallpaperId.NAVY_LATTICE,
    val bubbleStyle: BubbleStyle = BubbleStyle.ROUNDED,
    val fontScale: FontScaleOption = FontScaleOption.MEDIUM
)

val LocalAatifExtras = staticCompositionLocalOf { AatifExtras() }
val LocalThemeConfig = staticCompositionLocalOf { ThemeConfig() }

val AatifShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun buildColorScheme(config: ThemeConfig): Pair<ColorScheme, AatifExtras> {
    val accent = config.accentOverride?.color
    val bgOverride = if (config.amoledOverride && config.themeId.darkTheme) Color.Black else null
    val surfOverride = if (config.amoledOverride && config.themeId.darkTheme) Color(0xFF090B0E) else null

    return when (config.themeId) {
        AppThemeId.MIDNIGHT_NAVY -> {
            val primary = accent ?: Emerald500
            val bg = bgOverride ?: MidnightNavy900
            val surf = surfOverride ?: MidnightNavy850
            darkColorScheme(
                primary = primary,
                onPrimary = MidnightNavy950,
                primaryContainer = Emerald900,
                onPrimaryContainer = Emerald300,
                secondary = SoftCyan400,
                onSecondary = MidnightNavy950,
                secondaryContainer = SoftCyan900,
                onSecondaryContainer = SoftCyan300,
                tertiary = ChampagneGold,
                onTertiary = MidnightNavy950,
                tertiaryContainer = GoldContainerDark,
                onTertiaryContainer = SoftGold,
                background = bg,
                onBackground = Color(0xFFF1F5F9),
                surface = surf,
                onSurface = Color(0xFFF1F5F9),
                surfaceVariant = MidnightNavy800,
                onSurfaceVariant = Color(0xFF9FB2CC),
                outline = MidnightNavy700,
                error = RoseError,
                onError = Color.White
            ) to AatifExtras(
                goldAccent = ChampagneGold,
                softCyan = SoftCyan400,
                bubbleOutgoing = primary.copy(alpha = 0.28f),
                bubbleIncoming = MidnightNavy800,
                bubbleOnOutgoing = Color(0xFFF8FAFC),
                bubbleOnIncoming = Color(0xFFE2E8F0),
                cardStroke = Color(0xFF1E3254),
                darkSurface = true,
                bubbleStyle = config.bubbleStyle,
                wallpaperId = config.wallpaperId
            )
        }
        AppThemeId.EMERALD_PREMIUM -> {
            val primary = accent ?: Emerald400
            val bg = bgOverride ?: EmeraldDeepBg
            darkColorScheme(
                primary = primary,
                onPrimary = EmeraldDeepBg,
                primaryContainer = Emerald900,
                onPrimaryContainer = Emerald300,
                secondary = ChampagneGold,
                onSecondary = EmeraldDeepBg,
                secondaryContainer = GoldContainerDark,
                onSecondaryContainer = SoftGold,
                tertiary = SoftCyan400,
                background = bg,
                onBackground = Color(0xFFECFDF5),
                surface = surfOverride ?: EmeraldDeepSurface,
                onSurface = Color(0xFFECFDF5),
                surfaceVariant = EmeraldDeepHigh,
                onSurfaceVariant = Color(0xFF96C7B7),
                outline = Color(0xFF1A473C),
                error = RoseError
            ) to AatifExtras(
                goldAccent = ChampagneGold,
                softCyan = SoftCyan400,
                bubbleOutgoing = Emerald900,
                bubbleIncoming = EmeraldDeepHigh,
                cardStroke = Color(0xFF174A3D),
                darkSurface = true,
                bubbleStyle = config.bubbleStyle,
                wallpaperId = config.wallpaperId
            )
        }
        AppThemeId.OCEAN_BLUE -> {
            val primary = accent ?: OceanAccent
            darkColorScheme(
                primary = primary,
                onPrimary = OceanDeepBg,
                primaryContainer = SoftCyan900,
                onPrimaryContainer = SoftCyan300,
                secondary = Emerald400,
                onSecondary = OceanDeepBg,
                tertiary = ChampagneGold,
                background = bgOverride ?: OceanDeepBg,
                onBackground = Color(0xFFF0F9FF),
                surface = surfOverride ?: OceanDeepSurface,
                onSurface = Color(0xFFF0F9FF),
                surfaceVariant = OceanDeepHigh,
                onSurfaceVariant = Color(0xFF93BAD4),
                outline = Color(0xFF1D4363),
                error = RoseError
            ) to AatifExtras(
                goldAccent = ChampagneGold,
                softCyan = SoftCyan300,
                bubbleOutgoing = Color(0xFF0C4A6E),
                bubbleIncoming = OceanDeepHigh,
                cardStroke = Color(0xFF1A4161),
                darkSurface = true,
                bubbleStyle = config.bubbleStyle,
                wallpaperId = config.wallpaperId
            )
        }
        AppThemeId.ROYAL_PURPLE -> {
            val primary = accent ?: RoyalAccent
            darkColorScheme(
                primary = primary,
                onPrimary = RoyalDeepBg,
                primaryContainer = Color(0xFF3B2475),
                onPrimaryContainer = Color(0xFFDDD6FE),
                secondary = SoftCyan400,
                onSecondary = RoyalDeepBg,
                tertiary = ChampagneGold,
                background = bgOverride ?: RoyalDeepBg,
                onBackground = Color(0xFFF5F3FF),
                surface = surfOverride ?: RoyalDeepSurface,
                onSurface = Color(0xFFF5F3FF),
                surfaceVariant = RoyalDeepHigh,
                onSurfaceVariant = Color(0xFFB4A7D6),
                outline = Color(0xFF392964),
                error = RoseError
            ) to AatifExtras(
                goldAccent = ChampagneGold,
                softCyan = SoftCyan400,
                bubbleOutgoing = Color(0xFF3B2475),
                bubbleIncoming = RoyalDeepHigh,
                cardStroke = Color(0xFF382863),
                darkSurface = true,
                bubbleStyle = config.bubbleStyle,
                wallpaperId = config.wallpaperId
            )
        }
        AppThemeId.SUNSET_GOLD -> {
            val primary = accent ?: SunsetAccent
            darkColorScheme(
                primary = primary,
                onPrimary = SunsetDeepBg,
                primaryContainer = Color(0xFF523309),
                onPrimaryContainer = SoftGold,
                secondary = SunsetSecondary,
                onSecondary = SunsetDeepBg,
                tertiary = Emerald400,
                background = bgOverride ?: SunsetDeepBg,
                onBackground = Color(0xFFFFFBEB),
                surface = surfOverride ?: SunsetDeepSurface,
                onSurface = Color(0xFFFFFBEB),
                surfaceVariant = SunsetDeepHigh,
                onSurfaceVariant = Color(0xFFD6B99A),
                outline = Color(0xFF543922),
                error = RoseError
            ) to AatifExtras(
                goldAccent = SoftGold,
                softCyan = SunsetSecondary,
                bubbleOutgoing = Color(0xFF5A370A),
                bubbleIncoming = SunsetDeepHigh,
                cardStroke = Color(0xFF4F361F),
                darkSurface = true,
                bubbleStyle = config.bubbleStyle,
                wallpaperId = config.wallpaperId
            )
        }
        AppThemeId.AMOLED_BLACK -> {
            val primary = accent ?: Emerald500
            darkColorScheme(
                primary = primary,
                onPrimary = Color.Black,
                primaryContainer = Color(0xFF05382B),
                onPrimaryContainer = Emerald300,
                secondary = SoftCyan400,
                onSecondary = Color.Black,
                tertiary = ChampagneGold,
                background = Color.Black,
                onBackground = Color(0xFFF8FAFC),
                surface = Color(0xFF080A0D),
                onSurface = Color(0xFFF8FAFC),
                surfaceVariant = Color(0xFF13171D),
                onSurfaceVariant = Color(0xFF94A3B8),
                outline = Color(0xFF232B36),
                error = RoseError
            ) to AatifExtras(
                goldAccent = ChampagneGold,
                softCyan = SoftCyan400,
                bubbleOutgoing = Color(0xFF064E3B),
                bubbleIncoming = Color(0xFF13171D),
                cardStroke = Color(0xFF202731),
                darkSurface = true,
                bubbleStyle = config.bubbleStyle,
                wallpaperId = config.wallpaperId
            )
        }
        AppThemeId.CLASSIC_LIGHT -> {
            val primary = accent ?: Color(0xFF047857)
            lightColorScheme(
                primary = primary,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD1FAE5),
                onPrimaryContainer = Color(0xFF064E3B),
                secondary = Color(0xFF0284C7),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFE0F2FE),
                onSecondaryContainer = Color(0xFF0C4A6E),
                tertiary = Color(0xFFB48A18),
                onTertiary = Color.White,
                background = LightCanvas,
                onBackground = InkDark,
                surface = LightSurface,
                onSurface = InkDark,
                surfaceVariant = LightSurfaceAlt,
                onSurfaceVariant = InkMuted,
                outline = Color(0xFFCBD5E1),
                error = Color(0xFFDC2626)
            ) to AatifExtras(
                goldAccent = Color(0xFFB48A18),
                softCyan = Color(0xFF0284C7),
                bubbleOutgoing = Color(0xFFD1FAE5),
                bubbleIncoming = Color.White,
                bubbleOnOutgoing = Color(0xFF064E3B),
                bubbleOnIncoming = InkDark,
                statusOnline = Color(0xFF059669),
                statusBle = Color(0xFF0284C7),
                cardStroke = Color(0xFFDDE6F0),
                darkSurface = false,
                bubbleStyle = config.bubbleStyle,
                wallpaperId = config.wallpaperId
            )
        }
        AppThemeId.MINIMAL_GREY -> {
            val primary = accent ?: Color(0xFF5EEAD4)
            darkColorScheme(
                primary = primary,
                onPrimary = Color(0xFF0D1414),
                primaryContainer = Color(0xFF1F3B3A),
                onPrimaryContainer = Color(0xFFCCFBF1),
                secondary = Color(0xFF94A3B8),
                onSecondary = GreyCanvasDark,
                tertiary = SoftGold,
                background = bgOverride ?: GreyCanvasDark,
                onBackground = Color(0xFFF1F5F9),
                surface = surfOverride ?: GreySurfaceDark,
                onSurface = Color(0xFFF1F5F9),
                surfaceVariant = GreySurfaceHigh,
                onSurfaceVariant = Color(0xFF9CA3AF),
                outline = Color(0xFF39414B),
                error = RoseError
            ) to AatifExtras(
                goldAccent = SoftGold,
                softCyan = Color(0xFF94A3B8),
                bubbleOutgoing = Color(0xFF1F3B3A),
                bubbleIncoming = GreySurfaceHigh,
                cardStroke = Color(0xFF323942),
                darkSurface = true,
                bubbleStyle = config.bubbleStyle,
                wallpaperId = config.wallpaperId
            )
        }
    }
}

@Composable
fun AatifConnectTheme(
    config: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit
) {
    val (colors, extras) = buildColorScheme(config)
    val typography = buildAatifTypography(config.fontScale.multiplier)
    CompositionLocalProvider(
        LocalAatifExtras provides extras,
        LocalThemeConfig provides config
    ) {
        MaterialTheme(
            colorScheme = colors,
            typography = typography,
            shapes = AatifShapes,
            content = content
        )
    }
}
