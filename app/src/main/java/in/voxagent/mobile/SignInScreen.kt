package `in`.voxagent.mobile

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.voxagent.mobile.phoneui.VoiceArt
import `in`.voxagent.mobile.ui.VoxDarkScreen
import `in`.voxagent.mobile.ui.VoxLogo
import `in`.voxagent.mobile.ui.theme.*

@Composable
internal fun SignInScreen(statusMessage: String, onSignIn: () -> Unit, busy: Boolean = false) =
    VoxDarkScreen {
        BoxWithConstraints(
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF10142A), Color(0xFF080B15), Color(0xFF111629))
                    )
                )
                .safeDrawingPadding()
        ) {
            val height = maxHeight
            Column(
                Modifier.widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = height)
                    .padding(vertical = 24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.padding(horizontal = 26.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    VoxLogo(size = 36.dp, color = Color.White)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Vox",
                        color = Color.White,
                        fontFamily = VoxSpaceGroteskFontFamily,
                        fontSize = 28.sp,
                    )
                }
                VoiceArt(Modifier.fillMaxWidth().height((height * .34f).coerceIn(110.dp, 320.dp)))
                Column(
                    Modifier.padding(horizontal = 26.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        "Your day,\nin conversation.",
                        color = Color.White,
                        fontFamily = VoxSpaceGroteskFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                        letterSpacing = (-1).sp,
                    )
                    Text(
                        "Ask Vox what’s next, revisit a meeting or pick up a task on the go.",
                        color = Color(0xFFBBC5DF),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (statusMessage.isNotBlank()) Text(statusMessage, color = Color(0xFFFFB4A9))
                    Button(
                        onClick = onSignIn,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color(0xFF10142A),
                            ),
                    ) {
                        if (busy)
                            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else
                            Image(painterResource(R.drawable.ic_google), null, Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            if (busy) "Signing in…" else "Continue with Google",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
        }
    }
