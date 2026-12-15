package com.vidiohatak.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vidiohatak.domain.ColorPaletteId
import com.vidiohatak.domain.ThemeMode
import com.vidiohatak.domain.UserPreferences
import com.vidiohatak.ui.R

val CairoFontFamily = FontFamily(
    Font(R.font.cairo, FontWeight.Normal),
    Font(R.font.cairo, FontWeight.SemiBold),
    Font(R.font.cairo, FontWeight.Bold)
)

val TajawalFontFamily = FontFamily(
    Font(R.font.tajawal, FontWeight.Normal),
    Font(R.font.tajawal, FontWeight.Medium),
    Font(R.font.tajawal, FontWeight.Bold)
)

val VidiohatakTypography = Typography(
    displayLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 42.sp, letterSpacing = (-0.25).sp),
    headlineMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 31.sp),
    titleLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.Bold, fontSize = 19.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontFamily = TajawalFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = TajawalFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 21.sp),
    bodySmall = TextStyle(fontFamily = TajawalFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = CairoFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = TajawalFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp)
)

val VidiohatakShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private fun paletteColorScheme(paletteId: ColorPaletteId, isDark: Boolean): ColorScheme {
    return when (paletteId) {
        ColorPaletteId.OBSIDIAN_CYAN -> if (isDark) {
            darkColorScheme(
                primary = Color(0xFF00D2FF),
                onPrimary = Color(0xFF04222B),
                primaryContainer = Color(0xFF0B3545),
                onPrimaryContainer = Color(0xFFB3F0FF),
                secondary = Color(0xFFFFB703),
                onSecondary = Color(0xFF2B1C00),
                secondaryContainer = Color(0xFF3E2C06),
                onSecondaryContainer = Color(0xFFFFE4A3),
                tertiary = Color(0xFF38BDF8),
                background = Color(0xFF090F1A),
                onBackground = Color(0xFFEAF2FA),
                surface = Color(0xFF10192D),
                onSurface = Color(0xFFEAF2FA),
                surfaceVariant = Color(0xFF17243D),
                onSurfaceVariant = Color(0xFFB3C3DC),
                surfaceContainerLow = Color(0xFF0D1526),
                surfaceContainer = Color(0xFF131E34),
                surfaceContainerHigh = Color(0xFF1A2844),
                outline = Color(0xFF2E4366),
                outlineVariant = Color(0xFF20304C),
                error = Color(0xFFFF6B6B)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF0077B6),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD3F1FF),
                onPrimaryContainer = Color(0xFF00263B),
                secondary = Color(0xFFD97706),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFEF0C7),
                onSecondaryContainer = Color(0xFF3F2000),
                background = Color(0xFFF3F7FC),
                onBackground = Color(0xFF0F172A),
                surface = Color(0xFFFFFFFF),
                onSurface = Color(0xFF0F172A),
                surfaceVariant = Color(0xFFE5EEF8),
                onSurfaceVariant = Color(0xFF3E5068),
                surfaceContainerLow = Color(0xFFF8FBFF),
                surfaceContainer = Color(0xFFEEF4FB),
                surfaceContainerHigh = Color(0xFFE3ECF7),
                outline = Color(0xFFBDCCE0),
                outlineVariant = Color(0xFFD8E3F0)
            )
        }

        ColorPaletteId.ROYAL_EMERALD -> if (isDark) {
            darkColorScheme(
                primary = Color(0xFF10B981),
                onPrimary = Color(0xFF022C1E),
                primaryContainer = Color(0xFF094231),
                onPrimaryContainer = Color(0xFFA7F3D0),
                secondary = Color(0xFFF59E0B),
                onSecondary = Color(0xFF2D1900),
                secondaryContainer = Color(0xFF3D2905),
                onSecondaryContainer = Color(0xFFFDE68A),
                background = Color(0xFF071310),
                onBackground = Color(0xFFE9F7F2),
                surface = Color(0xFF0E1F1A),
                surfaceVariant = Color(0xFF162F28),
                onSurface = Color(0xFFE9F7F2),
                onSurfaceVariant = Color(0xFFA8C9BE),
                surfaceContainerLow = Color(0xFF0B1915),
                surfaceContainer = Color(0xFF112620),
                surfaceContainerHigh = Color(0xFF18342B),
                outline = Color(0xFF294E43),
                outlineVariant = Color(0xFF1D3A31)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF059669),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFD1FAE5),
                onPrimaryContainer = Color(0xFF022C1E),
                secondary = Color(0xFFD97706),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFEF3C7),
                onSecondaryContainer = Color(0xFF3A1E00),
                background = Color(0xFFF2FAF7),
                onBackground = Color(0xFF0B1F19),
                surface = Color.White,
                onSurface = Color(0xFF0B1F19),
                surfaceVariant = Color(0xFFE0F2EB),
                onSurfaceVariant = Color(0xFF38594F),
                surfaceContainerLow = Color(0xFFF7FCFA),
                surfaceContainer = Color(0xFFEDF7F3),
                surfaceContainerHigh = Color(0xFFE2F1EB),
                outline = Color(0xFFB5D8CC),
                outlineVariant = Color(0xFFD5EBE3)
            )
        }

        ColorPaletteId.SUNSET_AMBER -> if (isDark) {
            darkColorScheme(
                primary = Color(0xFFF59E0B),
                onPrimary = Color(0xFF2A1700),
                primaryContainer = Color(0xFF472905),
                onPrimaryContainer = Color(0xFFFDE68A),
                secondary = Color(0xFFFB7185),
                onSecondary = Color(0xFF330610),
                secondaryContainer = Color(0xFF4A1320),
                onSecondaryContainer = Color(0xFFFFD6DD),
                background = Color(0xFF140F0C),
                onBackground = Color(0xFFFAF3EE),
                surface = Color(0xFF1E1713),
                surfaceVariant = Color(0xFF2E221B),
                onSurface = Color(0xFFFAF3EE),
                onSurfaceVariant = Color(0xFFD5BFB2),
                surfaceContainerLow = Color(0xFF1A130F),
                surfaceContainer = Color(0xFF241B16),
                surfaceContainerHigh = Color(0xFF2F231C),
                outline = Color(0xFF4F3B30),
                outlineVariant = Color(0xFF392B23),
                error = Color(0xFFFF6B6B)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFB45309),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFEF3C7),
                onPrimaryContainer = Color(0xFF381A00),
                secondary = Color(0xFFE11D48),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFFFE4E6),
                onSecondaryContainer = Color(0xFF4C0519),
                background = Color(0xFFFCF8F4),
                onBackground = Color(0xFF241812),
                surface = Color.White,
                onSurface = Color(0xFF241812),
                surfaceVariant = Color(0xFFF5EAE0),
                onSurfaceVariant = Color(0xFF664E3F),
                surfaceContainerLow = Color(0xFFFFFBF7),
                surfaceContainer = Color(0xFFF9F1EA),
                surfaceContainerHigh = Color(0xFFF2E6DC),
                outline = Color(0xFFDFC8B6),
                outlineVariant = Color(0xFFEEE0D4)
            )
        }

        ColorPaletteId.CRIMSON_ROSE -> if (isDark) {
            darkColorScheme(
                primary = Color(0xFFF43F5E),
                onPrimary = Color.White,
                primaryContainer = Color(0xFF4B1222),
                onPrimaryContainer = Color(0xFFFFCCD6),
                secondary = Color(0xFFA78BFA),
                onSecondary = Color(0xFF1F0B47),
                secondaryContainer = Color(0xFF351B6B),
                onSecondaryContainer = Color(0xFFE9DDFF),
                background = Color(0xFF140D13),
                onBackground = Color(0xFFFAEFF6),
                surface = Color(0xFF1F131D),
                surfaceVariant = Color(0xFF2F1E2C),
                onSurface = Color(0xFFFAEFF6),
                onSurfaceVariant = Color(0xFFD3B9C9),
                surfaceContainerLow = Color(0xFF1A1018),
                surfaceContainer = Color(0xFF251722),
                surfaceContainerHigh = Color(0xFF311F2D),
                outline = Color(0xFF52344B),
                outlineVariant = Color(0xFF3B2436),
                error = Color(0xFFFF6B6B)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFFBE123C),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFFFE4E6),
                onPrimaryContainer = Color(0xFF4C0519),
                secondary = Color(0xFF7C3AED),
                onSecondary = Color.White,
                secondaryContainer = Color(0xFFEDE9FE),
                onSecondaryContainer = Color(0xFF2E1065),
                background = Color(0xFFFDF6F8),
                onBackground = Color(0xFF24121B),
                surface = Color.White,
                onSurface = Color(0xFF24121B),
                surfaceVariant = Color(0xFFF6E6EB),
                onSurfaceVariant = Color(0xFF6B4856),
                surfaceContainerLow = Color(0xFFFFFAFB),
                surfaceContainer = Color(0xFFF9EFF2),
                surfaceContainerHigh = Color(0xFFF4E4EA),
                outline = Color(0xFFE3C2CD),
                outlineVariant = Color(0xFFF0DCE3)
            )
        }

        ColorPaletteId.DYNAMIC -> paletteColorScheme(ColorPaletteId.OBSIDIAN_CYAN, isDark)
    }
}

@Composable
fun VidiohatakTheme(
    preferences: UserPreferences,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (preferences.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }

    val context = LocalContext.current
    val colorScheme = if (preferences.paletteId == ColorPaletteId.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        paletteColorScheme(preferences.paletteId, useDark)
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * preferences.fontScale).coerceIn(0.8f, 1.8f)
    )

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VidiohatakTypography,
            shapes = VidiohatakShapes,
            content = content
        )
    }
}
