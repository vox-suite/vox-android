package `in`.voxagent.mobile

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.work.WorkManager
import `in`.voxagent.mobile.auth.AuthError
import `in`.voxagent.mobile.auth.AuthManager
import `in`.voxagent.mobile.net.VoxHttp
import `in`.voxagent.mobile.phone.PhoneApi
import `in`.voxagent.mobile.phone.PhoneStatus
import `in`.voxagent.mobile.ui.PermissionsScreen
import `in`.voxagent.mobile.ui.PhoneVerificationFlow
import kotlinx.coroutines.launch

@Composable
fun AppRoot(authManager: AuthManager, activity: ComponentActivity) {
    val scope = rememberCoroutineScope()
    var sessionToken by remember { mutableStateOf(authManager.currentToken()) }
    val signedIn = sessionToken != null
    var restoring by remember { mutableStateOf(!signedIn && authManager.canRenew()) }
    LaunchedEffect(signedIn) {
        if (restoring) {
            if (authManager.renew()) sessionToken = authManager.currentToken()
            restoring = false
        } else if (signedIn && authManager.canRenew()) {
            while (signedIn) {
                kotlinx.coroutines.delay(authManager.untilRenewal().coerceAtLeast(1000L))
                if (!authManager.renew()) {
                    if (authManager.currentToken() == null) {
                        sessionToken = null
                        break
                    }
                    kotlinx.coroutines.delay(15000L)
                } else sessionToken = authManager.currentToken()
            }
        }
    }
    LaunchedEffect(Unit) {
        VoxHttp.unauthorized.collect {
            authManager.signOut()
            sessionToken = null
        }
    }
    var phoneStatus by remember(signedIn) { mutableStateOf<PhoneStatus?>(null) }
    var phoneVerifySkipped by remember(signedIn) { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val work = WorkManager.getInstance(activity)
        listOf("sms_sync", "sms_sync_now", "sms_backfill").forEach(work::cancelUniqueWork)
    }

    var locationPermissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val preferences = remember(activity) { activity.getPreferences(Context.MODE_PRIVATE) }
    var permissionsPromptOpen by rememberSaveable {
        mutableStateOf(!preferences.getBoolean("permissions_reviewed", false))
    }
    var permissionsPromptForced by rememberSaveable { mutableStateOf(false) }
    val runtimePermissionsLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            result ->
            micGranted = result[Manifest.permission.RECORD_AUDIO] ?: micGranted
            val fine = result[Manifest.permission.ACCESS_FINE_LOCATION] ?: locationPermissionGranted
            locationPermissionGranted = fine
        }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        fun granted(permission: String) =
            ContextCompat.checkSelfPermission(activity, permission) ==
                PackageManager.PERMISSION_GRANTED
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                micGranted = granted(Manifest.permission.RECORD_AUDIO)
                locationPermissionGranted = granted(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(signedIn) {
        if (!signedIn) return@LaunchedEffect
        val token = authManager.currentToken() ?: return@LaunchedEffect
        runCatching { PhoneApi.status(token) }.onSuccess { phoneStatus = it }
    }

    if (restoring) {
        androidx.compose.material3.LinearProgressIndicator()
        return
    }
    if (!signedIn) {
        SignInScreen(
            statusMessage = statusMessage,
            busy = busy,
            onSignIn = {
                scope.launch {
                    busy = true
                    val result = authManager.signIn()
                    busy = false
                    if (result.isSuccess) sessionToken = authManager.currentToken()
                    statusMessage =
                        if (result.isSuccess) {
                            ""
                        } else {
                            val error = result.exceptionOrNull()
                            if (error is AuthError) error.message ?: "Sign-in failed"
                            else "Couldn’t sign in. Check your connection and try again."
                        }
                }
            },
        )
        return
    }

    val currentPhone = phoneStatus
    val phoneToken = authManager.currentToken()
    if (
        currentPhone != null &&
            phoneToken != null &&
            !currentPhone.phone_verified &&
            !phoneVerifySkipped
    ) {
        PhoneVerificationFlow(
            token = phoneToken,
            status = currentPhone,
            onVerified = { phoneStatus = PhoneStatus(has_phone = true, phone_verified = true) },
            onSkip = { phoneVerifySkipped = true },
        )
        return
    }

    val allPermissionsSet = micGranted && locationPermissionGranted
    LaunchedEffect(allPermissionsSet) {
        if (allPermissionsSet && !permissionsPromptForced) permissionsPromptOpen = false
    }

    if (permissionsPromptOpen && (permissionsPromptForced || !allPermissionsSet)) {
        PermissionsScreen(
            micOn = micGranted,
            locationOn = locationPermissionGranted,
            onToggleMic = { on ->
                if (on) {
                    runtimePermissionsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                } else {
                    openAppSettings(activity)
                }
            },
            onToggleLocation = { on ->
                if (on) {
                    runtimePermissionsLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        )
                    )
                } else {
                    openAppSettings(activity)
                }
            },
            onOpenSettings = { openAppSettings(activity) },
            onAllowAll = {
                runtimePermissionsLauncher.launch(
                    arrayOf(
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    )
                )
            },
            onClose = {
                preferences.edit { putBoolean("permissions_reviewed", true) }
                permissionsPromptOpen = false
                permissionsPromptForced = false
            },
        )
        return
    }

    var userProfileState by remember(signedIn) { mutableStateOf(authManager.userProfile()) }

    LaunchedEffect(signedIn) {
        if (
            signedIn &&
                (userProfileState.avatarUrl.isNullOrBlank() ||
                    userProfileState.displayName.isNullOrBlank())
        ) {
            val refreshed = authManager.tryRefreshProfile()
            if (refreshed != null) {
                userProfileState = refreshed
            }
        }
    }

    HomeScreen(
        token = sessionToken,
        userProfile = userProfileState,
        locationPermissionGranted = locationPermissionGranted,
        onSignOut = {
            authManager.signOut()
            sessionToken = null
        },
        onSyncProfile = {
            scope.launch { authManager.tryRefreshProfile()?.let { userProfileState = it } }
        },
        onReviewPermissions = {
            permissionsPromptForced = true
            permissionsPromptOpen = true
        },
        permissionsAllSet = allPermissionsSet,
        verifyForVoice =
            if (currentPhone?.phone_verified == false) {
                { phoneVerifySkipped = false }
            } else null,
    )
}
