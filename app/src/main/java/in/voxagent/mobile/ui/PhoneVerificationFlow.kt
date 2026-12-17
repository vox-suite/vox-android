package `in`.voxagent.mobile.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import `in`.voxagent.mobile.net.VoxHttpException
import `in`.voxagent.mobile.phone.PhoneApi
import `in`.voxagent.mobile.phone.PhoneStatus
import `in`.voxagent.mobile.phone.normalizePhone
import `in`.voxagent.mobile.phone.phoneErrorMessage
import `in`.voxagent.mobile.ui.theme.VoxSpaceGroteskFontFamily
import `in`.voxagent.mobile.usesCore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val CODE_LENGTH = 6
private const val RESEND_SECONDS = 30

@Composable
fun PhoneVerificationFlow(
    token: String,
    status: PhoneStatus,
    onVerified: () -> Unit,
    onSkip: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var linked by remember { mutableStateOf(status.has_phone) }
    var phone by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var codeSent by remember { mutableStateOf(status.pending != null) }
    var last4 by remember { mutableStateOf(status.pending.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var cooldown by remember { mutableIntStateOf(0) }

    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown -= 1
        }
    }

    fun sendLegacyCode() {
        busy = true
        error = ""
        scope.launch {
            runCatching { PhoneApi.startVerification(token) }
                .onSuccess {
                    last4 = it
                    codeSent = true
                    code = ""
                    cooldown = RESEND_SECONDS
                }
                .onFailure { error = phoneErrorMessage(it) }
            busy = false
        }
    }

    fun linkNumber() {
        val normalized = normalizePhone(phone)
        if (normalized == null) {
            error = "Include the country code with a leading +, e.g. +15550001234"
            return
        }
        busy = true
        error = ""
        scope.launch {
            runCatching { PhoneApi.link(token, normalized) }
                .onSuccess {
                    linked = true
                    if (usesCore) {
                        codeSent = true
                        code = ""
                        last4 = normalized.takeLast(4)
                        cooldown = RESEND_SECONDS
                    }
                    busy = false
                    if (!usesCore) sendLegacyCode()
                }
                .onFailure {
                    error =
                        if (it is VoxHttpException && it.statusCode == 409) {
                            phoneErrorMessage(it)
                        } else {
                            "Couldn't save your number. Check it and try again."
                        }
                    busy = false
                }
        }
    }

    fun sendCode() {
        if (usesCore) {
            if (phone.isBlank()) {
                linked = false
                codeSent = false
            } else linkNumber()
            return
        }
        sendLegacyCode()
    }

    fun confirmCode() {
        busy = true
        error = ""
        scope.launch {
            runCatching { PhoneApi.confirm(token, code) }
                .onSuccess { onVerified() }
                .onFailure {
                    error = phoneErrorMessage(it)
                    busy = false
                }
        }
    }

    BackHandler { if (!busy) onSkip() }
    Column(
        Modifier.fillMaxSize()
            .safeDrawingPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        VoxLogo(size = 76.dp)
        Text(
            if (codeSent) "Enter your code" else "Set up voice calls",
            style = MaterialTheme.typography.headlineLarge,
            fontFamily = VoxSpaceGroteskFontFamily,
        )
        Text(
            when {
                codeSent -> "Enter the code sent to the number ending in $last4."
                linked -> "Send a verification code to your linked number."
                else -> "Verify the number you’ll use to call Vox. Include your country code."
            }
        )
        if (!linked)
            OutlinedTextField(
                phone,
                { phone = it },
                Modifier.fillMaxWidth(),
                label = { Text("Phone number") },
                placeholder = { Text("+91 …") },
                enabled = !busy,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            )
        if (codeSent)
            OutlinedTextField(
                code,
                { code = it.filter(Char::isDigit).take(if (usesCore) 10 else CODE_LENGTH) },
                Modifier.fillMaxWidth(),
                label = { Text("Verification code") },
                enabled = !busy,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            )
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(
            shape = MaterialTheme.shapes.medium,
            onClick = {
                when {
                    codeSent -> confirmCode()
                    linked -> sendCode()
                    else -> linkNumber()
                }
            },
            enabled =
                !busy &&
                    (!codeSent ||
                        if (usesCore) code.length in 4..10 else code.length == CODE_LENGTH),
            modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        ) {
            Text(
                when {
                    busy -> "Please wait…"
                    codeSent -> "Verify"
                    usesCore || linked -> "Send code"
                    else -> "Continue"
                }
            )
        }
        if (codeSent)
            TextButton(enabled = !busy && cooldown == 0, onClick = ::sendCode) {
                Text(
                    when {
                        cooldown > 0 -> "Resend in ${cooldown}s"
                        usesCore && phone.isBlank() -> "Enter number again"
                        else -> "Resend code"
                    }
                )
            }
        TextButton(enabled = !busy, onClick = onSkip) { Text("Verify later") }
    }
}
