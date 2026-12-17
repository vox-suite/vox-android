package `in`.voxagent.mobile

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.repeatOnLifecycle
import `in`.voxagent.mobile.auth.UserProfile
import `in`.voxagent.mobile.control.*
import `in`.voxagent.mobile.control.AppDeviceLink
import `in`.voxagent.mobile.phoneui.*
import `in`.voxagent.mobile.ui.Destination
import `in`.voxagent.mobile.ui.VoxBottomNav
import `in`.voxagent.mobile.voice.*
import `in`.voxagent.mobile.voice.VoiceEvent
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun HomeScreen(
    token: String?,
    userProfile: UserProfile,
    locationPermissionGranted: Boolean,
    onSignOut: () -> Unit,
    onSyncProfile: (() -> Unit)? = null,
    onReviewPermissions: (() -> Unit)? = null,
    permissionsAllSet: Boolean = false,
    verifyForVoice: (() -> Unit)? = null,
) {
    val latestToken by rememberUpdatedState(token)
    val voiceContext = LocalContext.current
    val control = remember { AppControlState() }
    val appContext by control.context.collectAsState()
    var savedRoute by rememberSaveable { mutableStateOf("agent") }
    LaunchedEffect(control) { control.navigate(savedRoute) }
    LaunchedEffect(appContext.page) { savedRoute = control.context.value.page }
    val destination = Destination.from(appContext.page)
    var profileParent by rememberSaveable { mutableStateOf(Destination.Library) }
    fun navigate(page: Destination) {
        if (page == Destination.Profile) profileParent = destination
        control.navigate(page.route)
    }
    val parent =
        when (destination) {
            Destination.Profile -> profileParent
            Destination.Meetings,
            Destination.Map,
            Destination.Connections,
            Destination.Updates,
            Destination.Projects,
            Destination.Pulse,
            Destination.Spaces -> Destination.Library
            else -> Destination.Home
        }
    BackHandler(destination != Destination.Home) { navigate(parent) }
    val deviceLink = remember(control) { AppDeviceLink(voiceContext, control) { latestToken } }
    val voiceSession =
        remember(deviceLink) { VoiceSession(voiceContext) { deviceLink.awaitDevice() } }
    var voiceStatus by remember { mutableStateOf(VoiceStatus.IDLE) }
    val recordingCall by voiceSession.recording.collectAsState()
    val meetingStarted by `in`.voxagent.mobile.recordings.MeetingRecorder.started.collectAsState()
    var voiceMuted by remember { mutableStateOf(false) }
    val voiceSnackbar = remember { androidx.compose.material3.SnackbarHostState() }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val permissionScope = androidx.compose.runtime.rememberCoroutineScope()
    val recordAudioLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) voiceSession.start()
            else
                permissionScope.launch {
                    voiceSnackbar.showSnackbar("Microphone permission is needed to call Vox")
                }
        }
    LaunchedEffect(voiceSession) { voiceSession.status.collect { voiceStatus = it } }
    DisposableEffect(voiceSession, lifecycleOwner) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) voiceSession.stop()
            }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    DisposableEffect(voiceSession, deviceLink) {
        onDispose {
            voiceSession.dispose()
            deviceLink.dispose()
        }
    }
    LaunchedEffect(lifecycleOwner, deviceLink) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            if (!usesCore) deviceLink.start()
            try {
                kotlinx.coroutines.awaitCancellation()
            } finally {
                deviceLink.stop()
            }
        }
    }
    LaunchedEffect(voiceSession) {
        voiceSession.events.collect { event ->
            if (event is VoiceEvent.Error) voiceSnackbar.showSnackbar(event.message)
        }
    }
    LaunchedEffect(voiceStatus) { if (voiceStatus != VoiceStatus.ACTIVE) voiceMuted = false }
    LaunchedEffect(token) { if (token == null) voiceSession.stop() }

    var voxSpeaking by remember { mutableStateOf(false) }
    LaunchedEffect(voiceStatus) {
        while (voiceStatus == VoiceStatus.ACTIVE) {
            voxSpeaking = voiceSession.isVoxSpeaking()
            delay(100)
        }
        voxSpeaking = false
    }

    val inCall = voiceStatus == VoiceStatus.ACTIVE || voiceStatus == VoiceStatus.CONNECTING
    fun talk() {
        if (inCall) return
        if (meetingStarted != null) {
            permissionScope.launch {
                voiceSnackbar.showSnackbar("Stop the meeting recording before starting a Vox call.")
            }
            return
        }
        if (verifyForVoice != null) return verifyForVoice()
        if (
            ContextCompat.checkSelfPermission(voiceContext, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
            voiceSession.start()
        else recordAudioLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    CompositionLocalProvider(LocalAppControl provides control) {
        Scaffold(
            modifier = Modifier.imePadding(),
            snackbarHost = { SnackbarHost(voiceSnackbar) },
            bottomBar = {
                if (inCall) {
                    VoiceControls(
                        voiceStatus,
                        voiceMuted,
                        voxSpeaking,
                        recording = recordingCall,
                        onRecord = voiceSession::startRecording,
                        onStopRecording = voiceSession::stopRecording,
                        onMute = {
                            voiceMuted = !voiceMuted
                            voiceSession.setMuted(voiceMuted)
                        },
                        onStop = voiceSession::stop,
                        onSend = voiceSession::sendText,
                        modifier = Modifier.navigationBarsPadding(),
                    )
                } else
                    Column {
                        if (meetingStarted != null && destination != Destination.Meetings)
                            `in`.voxagent.mobile.recordings.RecordingStatus(meetingStarted)
                        VoxBottomNav(destination, ::navigate, ::talk)
                    }
            },
        ) { padding ->
            Box(
                Modifier.fillMaxSize()
                    .then(
                        if (destination == Destination.Home) Modifier
                        else Modifier.padding(padding).consumeWindowInsets(padding)
                    )
            ) {
                val account = token ?: return@Box
                PhonePages(
                    destination,
                    account,
                    userProfile,
                    locationPermissionGranted,
                    permissionsAllSet,
                    inCall,
                    ::navigate,
                    { navigate(parent) },
                    padding,
                    onSyncProfile,
                    onReviewPermissions,
                    {
                        voiceSession.stop()
                        deviceLink.stop()
                        onSignOut()
                    },
                )
            }
        }
    }
}
