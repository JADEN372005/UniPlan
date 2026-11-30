package com.uniplan.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private fun getAccentPrimary(accent: String, dark: Boolean): Color = when (accent) {
    "TEAL" -> if (dark) Color(0xFF8AD6CA) else Color(0xFF3FA696)
    "LAVENDER" -> if (dark) Color(0xFFC3B5FF) else Color(0xFF8A74EE)
    "MINT" -> if (dark) Color(0xFFA6E3B8) else Color(0xFF4DAF6E)
    "BLUE" -> if (dark) Color(0xFFA9CBFF) else Color(0xFF5A8FE6)
    else -> if (dark) Color(0xFFFFA697) else TiimoPrimary
}

private fun getAccentContainer(accent: String, dark: Boolean): Color = when (accent) {
    "TEAL" -> if (dark) Color(0xFF1F4A44) else Color(0xFFD3F1EA)
    "LAVENDER" -> if (dark) Color(0xFF3A3166) else Color(0xFFE9E3FF)
    "MINT" -> if (dark) Color(0xFF234A30) else Color(0xFFD6F2DE)
    "BLUE" -> if (dark) Color(0xFF243E66) else Color(0xFFDCE9FF)
    else -> if (dark) Color(0xFF5A2E28) else Color(0xFFFFE3DC)
}

val TiimoShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun UniPlanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentColor: String = "CORAL",
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme(
            primary = getAccentPrimary(accentColor, true),
            onPrimary = TiimoBackgroundDark,
            primaryContainer = getAccentContainer(accentColor, true),
            onPrimaryContainer = TiimoInkDark,
            secondary = Color(0xFF8AD6CA),
            onSecondary = Color(0xFF0E2B27),
            secondaryContainer = Color(0xFF1F4A44),
            onSecondaryContainer = Color(0xFFD3F1EA),
            tertiary = Color(0xFFC3B5FF),
            onTertiary = Color(0xFF221A4D),
            tertiaryContainer = Color(0xFF3A3166),
            onTertiaryContainer = Color(0xFFE9E3FF),
            background = TiimoBackgroundDark,
            onBackground = TiimoInkDark,
            surface = TiimoBackgroundDark,
            onSurface = TiimoInkDark,
            surfaceVariant = TiimoSurfaceVariantDark,
            onSurfaceVariant = TiimoInkSoftDark,
            surfaceContainerLowest = Color(0xFF13111A),
            surfaceContainerLow = TiimoSurfaceDark,
            surfaceContainer = TiimoSurfaceDark,
            surfaceContainerHigh = TiimoSurfaceVariantDark,
            surfaceContainerHighest = Color(0xFF2A2636),
            outline = Color(0xFF5A546A),
            outlineVariant = TiimoOutlineDark,
            error = Color(0xFFFF9B8F)
        )
        else -> lightColorScheme(
            primary = getAccentPrimary(accentColor, false),
            onPrimary = Color.White,
            primaryContainer = getAccentContainer(accentColor, false),
            onPrimaryContainer = TiimoInk,
            secondary = TiimoSecondary,
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFD3F1EA),
            onSecondaryContainer = TiimoInk,
            tertiary = TiimoTertiary,
            onTertiary = Color.White,
            tertiaryContainer = Color(0xFFE9E3FF),
            onTertiaryContainer = TiimoInk,
            background = TiimoBackgroundLight,
            onBackground = TiimoInk,
            surface = TiimoBackgroundLight,
            onSurface = TiimoInk,
            surfaceVariant = TiimoSurfaceVariantLight,
            onSurfaceVariant = TiimoInkSoft,
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = Color(0xFFFCFAF7),
            surfaceContainer = TiimoSurfaceLight,
            surfaceContainerHigh = Color(0xFFF4EFE9),
            surfaceContainerHighest = Color.White, // Card mặc định: thẻ trắng trên nền kem
            outline = Color(0xFFCFC6BC),
            outlineVariant = TiimoOutlineLight,
            error = Color(0xFFD9534F)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = TiimoShapes,
        typography = Typography,
        content = content
    )
}
