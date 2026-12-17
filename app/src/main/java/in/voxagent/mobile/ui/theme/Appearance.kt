package `in`.voxagent.mobile.ui.theme

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.content.edit
import androidx.core.view.WindowCompat

internal enum class Appearance {
    Auto,
    Light,
    Dark,
}

internal enum class Accent(val swatch: Color, val light: Color, val dark: Color, val ink: Color) {
    Blue(
        Color(0xFF6598F5),
        com.vox.theme.VoxLightColors.Primary,
        com.vox.theme.VoxColors.Primary,
        com.vox.theme.VoxColors.OnPrimary,
    ),
    Red(Color(0xFFE95160), Color(0xFFAC243C), Color(0xFFFF9099), Color(0xFF340B15)),
    Orange(Color(0xFFF28532), Color(0xFF994108), Color(0xFFFFAB65), Color(0xFF351904)),
}

internal class AppearanceSetting(
    val mode: Appearance,
    val accent: Accent = Accent.Blue,
    val selectAccent: (Accent) -> Unit = {},
    val select: (Appearance) -> Unit,
)

internal val LocalAppearance = staticCompositionLocalOf<AppearanceSetting?> { null }

@Composable
internal fun PhoneTheme(content: @Composable () -> Unit) {
    val activity = requireNotNull(LocalActivity.current)
    val view = LocalView.current
    val prefs = remember(activity) { activity.getPreferences(Context.MODE_PRIVATE) }
    var mode by
        remember(prefs) {
            mutableStateOf(
                Appearance.entries.find { it.name == prefs.getString("appearance", null) }
                    ?: Appearance.Auto
            )
        }
    var accent by
        remember(prefs) {
            mutableStateOf(
                Accent.entries.find { it.name == prefs.getString("accent", null) } ?: Accent.Blue
            )
        }
    val setting =
        remember(mode, accent, prefs) {
            AppearanceSetting(
                mode,
                accent,
                { choice ->
                    accent = choice
                    prefs.edit { putString("accent", choice.name) }
                },
            ) { choice ->
                mode = choice
                prefs.edit { putString("appearance", choice.name) }
            }
        }
    val dark =
        when (mode) {
            Appearance.Auto -> isSystemInDarkTheme()
            Appearance.Light -> false
            Appearance.Dark -> true
        }
    DisposableEffect(view, dark) {
        val bars = WindowCompat.getInsetsController(activity.window, view)
        val status = bars.isAppearanceLightStatusBars
        val nav = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = !dark
        bars.isAppearanceLightNavigationBars = !dark
        onDispose {
            bars.isAppearanceLightStatusBars = status
            bars.isAppearanceLightNavigationBars = nav
        }
    }
    CompositionLocalProvider(LocalAppearance provides setting) { VoxTheme(dark, content) }
}
