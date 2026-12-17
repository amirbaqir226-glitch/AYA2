package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val AyaDarkColorScheme = darkColorScheme(
    primary = ElectricTeal,
    onPrimary = MidnightSapphire,
    primaryContainer = SoftTealContainer,
    onPrimaryContainer = ElectricTeal,
    secondary = WarmAmberGold,
    onSecondary = MidnightSapphire,
    secondaryContainer = SoftGoldContainer,
    onSecondaryContainer = WarmAmberGold,
    tertiary = EmeraldMint,
    onTertiary = MidnightSapphire,
    background = MidnightSapphire,
    onBackground = PearlText,
    surface = DeepIndigoSurface,
    onSurface = PearlText,
    surfaceVariant = ElevatedNavyCard,
    onSurfaceVariant = MistSecondaryText,
    surfaceContainerHigh = HighNavyCard,
    outline = SubtleBorderDark,
    error = RoseCoral,
    onError = Color.White
)

private val AyaLightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD0F4FF),
    onPrimaryContainer = Color(0xFF003546),
    secondary = AmberSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFECC2),
    onSecondaryContainer = Color(0xFF422800),
    tertiary = Color(0xFF0E9F6E),
    onTertiary = Color.White,
    background = PearlBackgroundLight,
    onBackground = DeepNavyTextLight,
    surface = PureWhiteSurfaceLight,
    onSurface = DeepNavyTextLight,
    surfaceVariant = SoftIceContainerLight,
    onSurfaceVariant = SlateTextLight,
    surfaceContainerHigh = Color(0xFFDCE8F4),
    outline = SubtleBorderLight,
    error = Color(0xFFD32F2F),
    onError = Color.White
)

val AyaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun AyaTheme(
    darkTheme: Boolean = true,
    useDynamicColor: Boolean = false,
    isRtl: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> AyaDarkColorScheme
        else -> AyaLightColorScheme
    }
    val layoutDirection = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AyaTypography,
            shapes = AyaShapes,
            content = content
        )
    }
}
