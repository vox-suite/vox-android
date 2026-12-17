package `in`.voxagent.mobile.ui

import android.animation.ValueAnimator
import android.graphics.ColorMatrixColorFilter
import android.graphics.drawable.Animatable
import android.os.Build
import android.widget.ImageView
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import `in`.voxagent.mobile.R
import `in`.voxagent.mobile.ui.theme.Accent
import `in`.voxagent.mobile.ui.theme.LocalAppearance

/** Animated WebP uses Android's frame decoder. The same poster backs the adaptive icon. */
@Composable
fun VoxLogo(modifier: Modifier = Modifier, size: Dp = 32.dp, animated: Boolean = false) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value
    val motion = animated && Build.VERSION.SDK_INT >= 28 && ValueAnimator.areAnimatorsEnabled()
    val accent = LocalAppearance.current?.accent ?: Accent.Blue
    // Remap blue highlights on the decoded frames without bundling extra animations.
    val filter =
        remember(accent) {
            when (accent) {
                Accent.Blue -> null
                Accent.Red ->
                    ColorMatrixColorFilter(
                        floatArrayOf(
                            0f,
                            0f,
                            1f,
                            0f,
                            0f,
                            .6f,
                            .4f,
                            0f,
                            0f,
                            0f,
                            .78f,
                            .22f,
                            0f,
                            0f,
                            0f,
                            0f,
                            0f,
                            0f,
                            1f,
                            0f,
                        )
                    )
                Accent.Orange ->
                    ColorMatrixColorFilter(
                        floatArrayOf(
                            0f,
                            0f,
                            1f,
                            0f,
                            0f,
                            0f,
                            .55f,
                            .45f,
                            0f,
                            0f,
                            1f,
                            0f,
                            0f,
                            0f,
                            0f,
                            0f,
                            0f,
                            0f,
                            1f,
                            0f,
                        )
                    )
            }
        }
    AndroidView(
        modifier = modifier.size(size),
        factory = { ImageView(it).apply { contentDescription = "Vox" } },
        onRelease = { (it.drawable as? Animatable)?.stop() },
        update = {
            it.setImageResource(if (motion) R.drawable.vox_orb_motion else R.drawable.vox_orb)
            it.colorFilter = filter
            (it.drawable as? Animatable)?.run {
                if (lifecycle.isAtLeast(Lifecycle.State.STARTED)) start() else stop()
            }
        },
    )
}
