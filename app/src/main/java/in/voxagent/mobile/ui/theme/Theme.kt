package `in`.voxagent.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private fun androidx.compose.ui.text.TextStyle.withInter() = copy(fontFamily = VoxInterFontFamily)

private val VoxTypography =
    Typography().let { base ->
        Typography(
            displayLarge = base.displayLarge.withInter(),
            displayMedium = base.displayMedium.withInter(),
            displaySmall = base.displaySmall.withInter(),
            headlineLarge = base.headlineLarge.withInter(),
            headlineMedium = base.headlineMedium.withInter(),
            headlineSmall = base.headlineSmall.withInter(),
            titleLarge = base.titleLarge.withInter(),
            titleMedium = base.titleMedium.withInter(),
            titleSmall = base.titleSmall.withInter(),
            bodyLarge = base.bodyLarge.withInter(),
            bodyMedium = base.bodyMedium.withInter(),
            bodySmall = base.bodySmall.withInter(),
            labelLarge = base.labelLarge.withInter(),
            labelMedium = base.labelMedium.withInter(),
            labelSmall = base.labelSmall.withInter(),
        )
    }

val VoxShapes =
    androidx.compose.material3.Shapes(
        extraSmall = RoundedCornerShape(6.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(22.dp),
        extraLarge = RoundedCornerShape(28.dp),
    )

val VoxLightColorScheme =
    lightColorScheme(
        background = Color(0xFFF6F7FC),
        onBackground = OffBlack,
        surface = Color.White,
        onSurface = OffBlack,
        surfaceVariant = PeriwinkleMist,
        onSurfaceVariant = Graphite,
        primary = Color(0xFF2856B8),
        primaryContainer = Color(0xFFDBE6FF),
        onPrimaryContainer = Color(0xFF153D8F),
        onPrimary = PureWhite,
        secondary = OffBlack,
        onSecondary = Color(0xFFF6F7FC),
        tertiary = Color(0xFF006B53),
        onTertiary = PureWhite,
        error = Crimson,
        onError = PureWhite,
        outline = Ash,
        outlineVariant = Ash.copy(alpha = 0.5f),
        scrim = Color.Black,
    )

val VoxDarkColorScheme =
    darkColorScheme(
        background = Color(0xFF0C0F18),
        onBackground = OffBlackInverted,
        surface = Color(0xFF171B27),
        onSurface = OffBlackInverted,
        surfaceVariant = PeriwinkleDark,
        onSurfaceVariant = Color(0xFFB7C1D6),
        primary = Color(0xFFAEC6FF),
        primaryContainer = Color(0xFF2C4068),
        onPrimaryContainer = Color(0xFFDCE7FF),
        onPrimary = Color(0xFF0D244B),
        secondary = OffBlackInverted,
        onSecondary = ParchmentDark,
        tertiary = Color(0xFF80E3C2),
        onTertiary = PureWhite,
        error = Crimson,
        onError = PureWhite,
        outline = AshDark,
        outlineVariant = AshDark.copy(alpha = 0.5f),
        scrim = Color.Black,
    )

@Composable
fun VoxTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colorScheme = if (darkTheme) VoxDarkColorScheme else VoxLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = VoxShapes,
        typography = VoxTypography,
        content = content,
    )
}
