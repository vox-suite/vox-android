package `in`.voxagent.mobile.map

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.vox.theme.VoxColors
import `in`.voxagent.mobile.ui.theme.Parchment
import `in`.voxagent.mobile.ui.theme.VoidBlack

@Composable
fun MissionMapBackground(
    modifier: Modifier = Modifier,
    locationPermissionGranted: Boolean,
    token: () -> String?,
    callActive: Boolean = false,
    voxSpeaking: Boolean = false,
    isDark: Boolean = MaterialTheme.colorScheme.background == VoxColors.Background,
    home: Boolean = false,
    rotating: Boolean = false,
    onGesture: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val controller =
        remember(lifecycleOwner, home) {
            MissionMapController(context, token, isDark, home).also { it.start() }
        }

    androidx.compose.runtime.SideEffect { controller.onGesture = onGesture }
    LaunchedEffect(controller, rotating) { controller.setRotation(rotating) }
    DisposableEffect(controller) {
        val observer = LifecycleEventObserver { _, event -> controller.onLifecycle(event) }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller.destroy()
        }
    }

    LaunchedEffect(controller, isDark) { controller.setTheme(isDark) }

    LaunchedEffect(controller, locationPermissionGranted) {
        controller.applyLocation(locationPermissionGranted)
    }

    LaunchedEffect(controller, callActive, voxSpeaking) {
        controller.setReaction(callActive, voxSpeaking)
    }

    Box(modifier = modifier.fillMaxSize().background(if (isDark) VoidBlack else Parchment)) {
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { controller.mapView })
    }
}
