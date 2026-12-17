package `in`.voxagent.mobile

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import `in`.voxagent.mobile.ui.VoxLogo

@Composable
internal fun SignInScreen(statusMessage: String, onSignIn: () -> Unit, busy: Boolean = false) {
    BoxWithConstraints(
        Modifier.fillMaxSize().safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        val orbSize = (maxHeight * .23f).coerceIn(84.dp, 168.dp)
        Column(
            Modifier.widthIn(max = 460.dp).verticalScroll(rememberScrollState()).padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            VoxLogo(size = orbSize, animated = true)
            Text("Sign in to Vox", style = MaterialTheme.typography.headlineLarge)
            Text(
                "Talk to your agent, manage tasks and revisit meetings on your phone.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onSignIn,
                enabled = !busy,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.padding(top = 10.dp).fillMaxWidth().heightIn(min = 56.dp),
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else Image(painterResource(R.drawable.ic_google), null, Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Text(
                    if (busy) "Signing in…" else "Continue with Google",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (statusMessage.isNotBlank())
                Text(statusMessage, color = MaterialTheme.colorScheme.error)
        }
    }
}
