package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.data.local.ThemePalette

internal val NamazVaktiLightColors = lightColorScheme(
    primary = AmberPrimaryLight,
    onPrimary = AmberOnPrimaryLight,
    primaryContainer = AmberPrimaryContainerLight,
    onPrimaryContainer = AmberOnPrimaryContainerLight,
    secondary = ClaySecondaryLight,
    onSecondary = ClayOnSecondaryLight,
    secondaryContainer = ClaySecondaryContainerLight,
    onSecondaryContainer = ClayOnSecondaryContainerLight,
    tertiary = OliveTertiaryLight,
    onTertiary = OliveOnTertiaryLight,
    tertiaryContainer = OliveTertiaryContainerLight,
    onTertiaryContainer = OliveOnTertiaryContainerLight,
    background = StoneBackgroundLight,
    onBackground = StoneOnSurfaceLight,
    surface = StoneSurfaceLight,
    onSurface = StoneOnSurfaceLight,
    surfaceVariant = StoneSurfaceVariantLight,
    onSurfaceVariant = StoneOnSurfaceVariantLight,
    outline = StoneOutlineLight,
)

internal val NamazVaktiDarkColors = darkColorScheme(
    primary = AmberPrimaryDark,
    onPrimary = AmberOnPrimaryDark,
    primaryContainer = AmberPrimaryContainerDark,
    onPrimaryContainer = AmberOnPrimaryContainerDark,
    secondary = ClaySecondaryDark,
    onSecondary = ClayOnSecondaryDark,
    secondaryContainer = ClaySecondaryContainerDark,
    onSecondaryContainer = ClayOnSecondaryContainerDark,
    tertiary = OliveTertiaryDark,
    onTertiary = OliveOnTertiaryDark,
    tertiaryContainer = OliveTertiaryContainerDark,
    onTertiaryContainer = OliveOnTertiaryContainerDark,
    background = StoneBackgroundDark,
    onBackground = StoneOnSurfaceDark,
    surface = StoneSurfaceDark,
    onSurface = StoneOnSurfaceDark,
    surfaceVariant = StoneSurfaceVariantDark,
    onSurfaceVariant = StoneOnSurfaceVariantDark,
    outline = StoneOutlineDark,
)

internal val EmeraldLightColors = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = EmeraldOnPrimaryLight,
    primaryContainer = EmeraldPrimaryContainerLight,
    onPrimaryContainer = EmeraldOnPrimaryContainerLight,
    secondary = EmeraldSecondaryLight,
    onSecondary = EmeraldOnSecondaryLight,
    secondaryContainer = EmeraldSecondaryContainerLight,
    onSecondaryContainer = EmeraldOnSecondaryContainerLight,
    tertiary = EmeraldTertiaryLight,
    onTertiary = EmeraldOnTertiaryLight,
    tertiaryContainer = EmeraldTertiaryContainerLight,
    onTertiaryContainer = EmeraldOnTertiaryContainerLight,
    background = EmeraldBackgroundLight,
    onBackground = EmeraldOnSurfaceLight,
    surface = EmeraldSurfaceLight,
    onSurface = EmeraldOnSurfaceLight,
    surfaceVariant = EmeraldSurfaceVariantLight,
    onSurfaceVariant = EmeraldOnSurfaceVariantLight,
    outline = EmeraldOutlineLight,
)

internal val EmeraldDarkColors = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldPrimaryContainerDark,
    onPrimaryContainer = EmeraldOnPrimaryContainerDark,
    secondary = EmeraldSecondaryDark,
    onSecondary = EmeraldOnSecondaryDark,
    secondaryContainer = EmeraldSecondaryContainerDark,
    onSecondaryContainer = EmeraldOnSecondaryContainerDark,
    tertiary = EmeraldTertiaryDark,
    onTertiary = EmeraldOnTertiaryDark,
    tertiaryContainer = EmeraldTertiaryContainerDark,
    onTertiaryContainer = EmeraldOnTertiaryContainerDark,
    background = EmeraldBackgroundDark,
    onBackground = EmeraldOnSurfaceDark,
    surface = EmeraldSurfaceDark,
    onSurface = EmeraldOnSurfaceDark,
    surfaceVariant = EmeraldSurfaceVariantDark,
    onSurfaceVariant = EmeraldOnSurfaceVariantDark,
    outline = EmeraldOutlineDark,
)

internal val IznikLightColors = lightColorScheme(
    primary = IznikPrimaryLight,
    onPrimary = IznikOnPrimaryLight,
    primaryContainer = IznikPrimaryContainerLight,
    onPrimaryContainer = IznikOnPrimaryContainerLight,
    secondary = IznikSecondaryLight,
    onSecondary = IznikOnSecondaryLight,
    secondaryContainer = IznikSecondaryContainerLight,
    onSecondaryContainer = IznikOnSecondaryContainerLight,
    tertiary = IznikTertiaryLight,
    onTertiary = IznikOnTertiaryLight,
    tertiaryContainer = IznikTertiaryContainerLight,
    onTertiaryContainer = IznikOnTertiaryContainerLight,
    background = IznikBackgroundLight,
    onBackground = IznikOnSurfaceLight,
    surface = IznikSurfaceLight,
    onSurface = IznikOnSurfaceLight,
    surfaceVariant = IznikSurfaceVariantLight,
    onSurfaceVariant = IznikOnSurfaceVariantLight,
    outline = IznikOutlineLight,
)

internal val IznikDarkColors = darkColorScheme(
    primary = IznikPrimaryDark,
    onPrimary = IznikOnPrimaryDark,
    primaryContainer = IznikPrimaryContainerDark,
    onPrimaryContainer = IznikOnPrimaryContainerDark,
    secondary = IznikSecondaryDark,
    onSecondary = IznikOnSecondaryDark,
    secondaryContainer = IznikSecondaryContainerDark,
    onSecondaryContainer = IznikOnSecondaryContainerDark,
    tertiary = IznikTertiaryDark,
    onTertiary = IznikOnTertiaryDark,
    tertiaryContainer = IznikTertiaryContainerDark,
    onTertiaryContainer = IznikOnTertiaryContainerDark,
    background = IznikBackgroundDark,
    onBackground = IznikOnSurfaceDark,
    surface = IznikSurfaceDark,
    onSurface = IznikOnSurfaceDark,
    surfaceVariant = IznikSurfaceVariantDark,
    onSurfaceVariant = IznikOnSurfaceVariantDark,
    outline = IznikOutlineDark,
)

internal val SapphireLightColors = lightColorScheme(
    primary = SapphirePrimaryLight,
    onPrimary = SapphireOnPrimaryLight,
    primaryContainer = SapphirePrimaryContainerLight,
    onPrimaryContainer = SapphireOnPrimaryContainerLight,
    secondary = SapphireSecondaryLight,
    onSecondary = SapphireOnSecondaryLight,
    secondaryContainer = SapphireSecondaryContainerLight,
    onSecondaryContainer = SapphireOnSecondaryContainerLight,
    tertiary = SapphireTertiaryLight,
    onTertiary = SapphireOnTertiaryLight,
    tertiaryContainer = SapphireTertiaryContainerLight,
    onTertiaryContainer = SapphireOnTertiaryContainerLight,
    background = SapphireBackgroundLight,
    onBackground = SapphireOnSurfaceLight,
    surface = SapphireSurfaceLight,
    onSurface = SapphireOnSurfaceLight,
    surfaceVariant = SapphireSurfaceVariantLight,
    onSurfaceVariant = SapphireOnSurfaceVariantLight,
    outline = SapphireOutlineLight,
)

internal val SapphireDarkColors = darkColorScheme(
    primary = SapphirePrimaryDark,
    onPrimary = SapphireOnPrimaryDark,
    primaryContainer = SapphirePrimaryContainerDark,
    onPrimaryContainer = SapphireOnPrimaryContainerDark,
    secondary = SapphireSecondaryDark,
    onSecondary = SapphireOnSecondaryDark,
    secondaryContainer = SapphireSecondaryContainerDark,
    onSecondaryContainer = SapphireOnSecondaryContainerDark,
    tertiary = SapphireTertiaryDark,
    onTertiary = SapphireOnTertiaryDark,
    tertiaryContainer = SapphireTertiaryContainerDark,
    onTertiaryContainer = SapphireOnTertiaryContainerDark,
    background = SapphireBackgroundDark,
    onBackground = SapphireOnSurfaceDark,
    surface = SapphireSurfaceDark,
    onSurface = SapphireOnSurfaceDark,
    surfaceVariant = SapphireSurfaceVariantDark,
    onSurfaceVariant = SapphireOnSurfaceVariantDark,
    outline = SapphireOutlineDark,
)

internal val RoseLightColors = lightColorScheme(
    primary = RosePrimaryLight,
    onPrimary = RoseOnPrimaryLight,
    primaryContainer = RosePrimaryContainerLight,
    onPrimaryContainer = RoseOnPrimaryContainerLight,
    secondary = RoseSecondaryLight,
    onSecondary = RoseOnSecondaryLight,
    secondaryContainer = RoseSecondaryContainerLight,
    onSecondaryContainer = RoseOnSecondaryContainerLight,
    tertiary = RoseTertiaryLight,
    onTertiary = RoseOnTertiaryLight,
    tertiaryContainer = RoseTertiaryContainerLight,
    onTertiaryContainer = RoseOnTertiaryContainerLight,
    background = RoseBackgroundLight,
    onBackground = RoseOnSurfaceLight,
    surface = RoseSurfaceLight,
    onSurface = RoseOnSurfaceLight,
    surfaceVariant = RoseSurfaceVariantLight,
    onSurfaceVariant = RoseOnSurfaceVariantLight,
    outline = RoseOutlineLight,
)

internal val RoseDarkColors = darkColorScheme(
    primary = RosePrimaryDark,
    onPrimary = RoseOnPrimaryDark,
    primaryContainer = RosePrimaryContainerDark,
    onPrimaryContainer = RoseOnPrimaryContainerDark,
    secondary = RoseSecondaryDark,
    onSecondary = RoseOnSecondaryDark,
    secondaryContainer = RoseSecondaryContainerDark,
    onSecondaryContainer = RoseOnSecondaryContainerDark,
    tertiary = RoseTertiaryDark,
    onTertiary = RoseOnTertiaryDark,
    tertiaryContainer = RoseTertiaryContainerDark,
    onTertiaryContainer = RoseOnTertiaryContainerDark,
    background = RoseBackgroundDark,
    onBackground = RoseOnSurfaceDark,
    surface = RoseSurfaceDark,
    onSurface = RoseOnSurfaceDark,
    surfaceVariant = RoseSurfaceVariantDark,
    onSurfaceVariant = RoseOnSurfaceVariantDark,
    outline = RoseOutlineDark,
)

data class ThemePaletteSwatch(
    val surfaceColor: Color,
    val primaryColor: Color,
    val accentColor: Color,
)

@Composable
fun themePaletteSwatch(palette: ThemePalette, darkTheme: Boolean): ThemePaletteSwatch {
    val scheme = resolveColorScheme(palette, darkTheme)
    return ThemePaletteSwatch(
        surfaceColor = scheme.surface,
        primaryColor = scheme.primary,
        accentColor = scheme.tertiary,
    )
}

@Composable
internal fun resolveColorScheme(
    palette: ThemePalette,
    darkTheme: Boolean,
): ColorScheme {
    val context = LocalContext.current
    return when (palette) {
        ThemePalette.STONE_AMBER -> if (darkTheme) NamazVaktiDarkColors else NamazVaktiLightColors
        ThemePalette.EMERALD_DOME -> if (darkTheme) EmeraldDarkColors else EmeraldLightColors
        ThemePalette.IZNIK_TURQUOISE -> if (darkTheme) IznikDarkColors else IznikLightColors
        ThemePalette.MIDNIGHT_SAPPHIRE -> if (darkTheme) SapphireDarkColors else SapphireLightColors
        ThemePalette.ROSE_COPPER -> if (darkTheme) RoseDarkColors else RoseLightColors
        ThemePalette.DYNAMIC_SYSTEM -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) NamazVaktiDarkColors else NamazVaktiLightColors
            }
        }
    }
}

@Composable
private fun Color.animatedThemeColor(): Color =
    animateColorAsState(
        targetValue = this,
        animationSpec = tween(durationMillis = 280),
        label = "theme_color_transition",
    ).value

@Composable
fun NamazVaktiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: ThemePalette = ThemePalette.STONE_AMBER,
    content: @Composable () -> Unit,
) {
    val target = resolveColorScheme(palette = palette, darkTheme = darkTheme)
    val animatedScheme = target.copy(
        primary = target.primary.animatedThemeColor(),
        onPrimary = target.onPrimary.animatedThemeColor(),
        primaryContainer = target.primaryContainer.animatedThemeColor(),
        onPrimaryContainer = target.onPrimaryContainer.animatedThemeColor(),
        secondary = target.secondary.animatedThemeColor(),
        secondaryContainer = target.secondaryContainer.animatedThemeColor(),
        tertiary = target.tertiary.animatedThemeColor(),
        tertiaryContainer = target.tertiaryContainer.animatedThemeColor(),
        background = target.background.animatedThemeColor(),
        onBackground = target.onBackground.animatedThemeColor(),
        surface = target.surface.animatedThemeColor(),
        onSurface = target.onSurface.animatedThemeColor(),
        surfaceVariant = target.surfaceVariant.animatedThemeColor(),
        onSurfaceVariant = target.onSurfaceVariant.animatedThemeColor(),
        outline = target.outline.animatedThemeColor(),
    )
    MaterialTheme(
        colorScheme = animatedScheme,
        typography = NamazVaktiTypography,
        content = content,
    )
}
