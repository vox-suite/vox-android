package `in`.voxagent.mobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vox.theme.*

private fun androidx.compose.ui.text.TextStyle.withInter() = copy(fontFamily = VoxInterFontFamily)

private val VoxTypography =
    Typography().let { base ->
        Typography(
            displayLarge = base.displayLarge.withInter(),
            displayMedium = base.displayMedium.withInter(),
            displaySmall = base.displaySmall.withInter(),
            headlineLarge =
                base.headlineLarge.copy(
                    fontFamily = VoxSpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
            headlineMedium =
                base.headlineMedium.copy(
                    fontFamily = VoxSpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
            headlineSmall =
                base.headlineSmall.copy(
                    fontFamily = VoxSpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
            titleLarge =
                base.titleLarge.copy(
                    fontFamily = VoxSpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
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
        small = RoundedCornerShape(VoxRadius.Control),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(VoxRadius.Card),
        extraLarge = RoundedCornerShape(24.dp),
    )

private val lightPalette =
    with(VoxLightColors) {
        val selected = Primary.copy(alpha = .10f).compositeOver(Surface)
        lightColorScheme(
            background = Background,
            onBackground = Text,
            surface = Surface,
            onSurface = Text,
            surfaceDim = Background,
            surfaceBright = Panel,
            surfaceContainerLowest = Background,
            surfaceContainerLow = Surface,
            surfaceContainer = SurfaceRaised,
            surfaceContainerHigh = Modal,
            surfaceContainerHighest = SurfaceAccent,
            surfaceVariant = SurfaceAccent,
            onSurfaceVariant = TextMuted,
            primary = Primary,
            onPrimary = OnPrimary,
            surfaceTint = Primary,
            primaryContainer = selected,
            onPrimaryContainer = Primary,
            secondary = TextMuted,
            onSecondary = Background,
            secondaryContainer = SurfaceAccent,
            onSecondaryContainer = Text,
            tertiary = Success,
            onTertiary = Background,
            error = Danger,
            onError = Background,
            outline = BorderStrong,
            outlineVariant = Border,
        )
    }

private val darkPalette =
    with(VoxColors) {
        val selected = Primary.copy(alpha = .10f).compositeOver(Surface)
        darkColorScheme(
            background = Background,
            onBackground = Text,
            surface = Surface,
            onSurface = Text,
            surfaceDim = Background,
            surfaceBright = Panel,
            surfaceContainerLowest = Background,
            surfaceContainerLow = Surface,
            surfaceContainer = SurfaceRaised,
            surfaceContainerHigh = Modal,
            surfaceContainerHighest = SurfaceAccent,
            surfaceVariant = SurfaceAccent,
            onSurfaceVariant = TextMuted,
            primary = Primary,
            onPrimary = OnPrimary,
            surfaceTint = Primary,
            primaryContainer = selected,
            onPrimaryContainer = Primary,
            secondary = TextMuted,
            onSecondary = Background,
            secondaryContainer = SurfaceAccent,
            onSecondaryContainer = Text,
            tertiary = Success,
            onTertiary = Background,
            error = Danger,
            onError = Background,
            outline = BorderStrong,
            outlineVariant = Border,
        )
    }

@Composable
fun VoxTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val base = if (darkTheme) darkPalette else lightPalette
    val accent = LocalAppearance.current?.accent ?: Accent.Blue
    val primary = if (darkTheme) accent.dark else accent.light
    val colorScheme =
        base.copy(
            primary = primary,
            onPrimary = if (darkTheme) accent.ink else base.onPrimary,
            surfaceTint = primary,
            primaryContainer = primary.copy(alpha = .10f).compositeOver(base.surface),
            onPrimaryContainer = primary,
        )

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = VoxShapes,
        typography = VoxTypography,
        content = content,
    )
}
