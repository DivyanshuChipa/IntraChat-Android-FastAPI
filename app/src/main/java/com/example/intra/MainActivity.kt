package com.example.intra

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.content.ContextCompat
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.intra.MyApplication.AppState
import com.example.intra.database.ChatDatabase
import com.example.intra.ui.theme.IntraTheme
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

enum class MainScreenDestination {
    SHARE,
    CALL,
    ABOUT,
    SMB,
    WEBDROP,
    INTRA_HOME,
    IPTV,
    SETTINGS,
    CHAT,
    CONTACTS,
    WELCOME
}

class MainActivity : ComponentActivity() {

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            val allGranted = permissions.entries.all { it.value }
            if (allGranted) {
                Log.d("PERMISSIONS", "✅ All permissions granted")
            } else {
                Log.w("PERMISSIONS", "⚠️ Some permissions denied")
            }
        }

    private lateinit var proximitySensor: ProximitySensor
    private val ringtoneManager by lazy { CallRingtoneManager.getInstance(this) }

    private var incomingCallData = mutableStateOf<Pair<String?, String?>>(null to null)
    private var sharedUris = mutableStateListOf<Uri>()
    private var sharedText = mutableStateOf<String?>(null)
    private var sharedMimeType = mutableStateOf<String?>(null)

    private var currentUploadViewModel: ChatViewModel? = null
    private var currentUploadReceiver: String? = null

    private val filePickerLauncher =
        registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
            if (uris.isNotEmpty()) {
                val files = uris.mapNotNull { uriToTempFile(this, it) }
                if (files.isNotEmpty()) {
                    currentUploadViewModel?.uploadMultipleFiles(files, currentUploadReceiver!!)
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

        checkAndRequestPermissions()

        handleIntent(intent)

        proximitySensor = ProximitySensor(this)

        val chatDao = ChatDatabase.getDatabase(applicationContext).chatDao()
        val settingsManager = SettingsManager(this)
        val chatViewModelFactory = ChatViewModelFactory(chatDao, settingsManager)

        setContent {
            IntraTheme {
                // 🎨 Unified Root Status Bar (Prevents black flicker across transitions)
                val isDark = isSystemInDarkTheme()
                val surfaceColor = MaterialTheme.colorScheme.surface
                val view = LocalView.current
                if (!view.isInEditMode) {
                    SideEffect {
                        val window = (view.context as android.app.Activity).window
                        val insetsController = WindowCompat.getInsetsController(window, view)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                            window.statusBarColor = surfaceColor.toArgb()
                            insetsController.isAppearanceLightStatusBars = !isDark
                        } else {
                            window.statusBarColor = if (isDark) surfaceColor.toArgb() else Color(0xFF6741A8).toArgb()
                        }
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {

                    val authViewModel: AuthViewModel = viewModel()
                    val chatViewModel: ChatViewModel =
                        viewModel(factory = chatViewModelFactory)
                    val callViewModel: CallViewModel = viewModel()
                    val contactViewModel: ContactViewModel = viewModel()

                    // ===============================
                    // 🆕 STEP 5E: EVENT LISTENER
                    // ===============================

                    // Jab message aaye, contact list ko refresh karo
                    LaunchedEffect(chatViewModel) {
                        chatViewModel.contactUpdateEvent.collect { updatedUser ->
                            Log.d("MAIN", "📱 Contact update event: $updatedUser")
                            contactViewModel.fetchContacts() // Refresh list
                        }
                    }

                    val isAuthenticated by authViewModel.isAuthenticated

                    LaunchedEffect(isAuthenticated) {
                        if (isAuthenticated && !WsManager.isConnected) {
                            val settings = SettingsManager(this@MainActivity)
                            val user = settings.getUsername()
                            if (!user.isNullOrEmpty()) {
                                if (settings.isBackgroundServiceEnabled()) {
                                    val serviceIntent = Intent(this@MainActivity, IntraBackgroundService::class.java)
                                    try {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                                            startForegroundService(serviceIntent)
                                        else startService(serviceIntent)
                                    } catch (e: Exception) {
                                        Log.e("MAIN", "Safe service start failed, falling back to direct connect", e)
                                        WsManager.connect(this@MainActivity, user)
                                    }
                                } else {
                                    Log.d("MAIN", "Connecting WebSocket directly (background service off)")
                                    WsManager.connect(this@MainActivity, user)
                                }
                            }
                        }
                    }

                    val (intentSender, intentPhoto) = incomingCallData.value
                    LaunchedEffect(intentSender, intentPhoto) {
                        if (intentSender != null) {
                            val fullPhotoUrl = if (intentPhoto != null && !intentPhoto.startsWith("http")) {
                                settingsManager.getBaseUrl().removeSuffix("/") + intentPhoto
                            } else intentPhoto

                            Log.d("MAIN", "📞 Opening call screen for: $intentSender with photo: $fullPhotoUrl")
                            callViewModel.onIncomingCall(intentSender, fullPhotoUrl)

                            if (MyApplication.AppState.pendingCallOffer != null) {
                                Log.d("MAIN", "✅ Restoring pending offer from AppState")
                                callViewModel.setIncomingOffer(MyApplication.AppState.pendingCallOffer!!)
                                MyApplication.AppState.pendingCallOffer = null
                            }
                            // Reset state after handling to avoid re-triggering on recomposition if not intended,
                            // though LaunchedEffect handles it via keys. Resetting is safer.
                            incomingCallData.value = null to null
                        }
                    }



                    LaunchedEffect(callViewModel.callActive) {
                        if (!callViewModel.callActive) {
                            Log.d("MAIN", "🗑️ Call ended, removing notification")
                            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                            nm.cancel(CALL_NOTIFICATION_ID)
                        }
                    }

                    val coroutineScope = rememberCoroutineScope()
                    val lumirVoiceManager = remember {
                        LumirVoiceCallManager(context = applicationContext, scope = coroutineScope)
                    }

                    val webRTCClient = remember {
                        WebRTCClient(
                            context = applicationContext,
                            sendSignal = { json ->
                                chatViewModel.sendRawSignal(json)
                            }
                        )
                    }
                    var showSettings by rememberSaveable { mutableStateOf(false) }
                    var showAbout by rememberSaveable { mutableStateOf(false) }
                    var showSmbBrowser by rememberSaveable { mutableStateOf(false) }
                    var showWebDrop by rememberSaveable { mutableStateOf(false) }
                    var showIntraHome by rememberSaveable { mutableStateOf(false) }
                    var showIptv by rememberSaveable { mutableStateOf(false) }
                    var currentChatReceiver by rememberSaveable { mutableStateOf<String?>(null) }
                    var showWelcomeTour by rememberSaveable { mutableStateOf(!settingsManager.hasSeenOnboarding()) }

                    LaunchedEffect(callViewModel.isRinging.value) {
                        if (callViewModel.isRinging.value) ringtoneManager.start()
                        else ringtoneManager.stop()
                    }

                    DisposableEffect(chatViewModel) {
                        chatViewModel.onCallSignal = { raw ->
                            try {
                                val json = JSONObject(raw)
                                when (json.optString("type")) {

                                    "call_request" -> {
                                        val sender = json.optString("sender")
                                        val rawPhoto = json.optString("profile_photo")
                                        val fullPhotoUrl = if (!rawPhoto.isNullOrEmpty() && rawPhoto != "null") {
                                            settingsManager.getBaseUrl().removeSuffix("/") + rawPhoto
                                        } else null

                                        callViewModel.onIncomingCall(sender, fullPhotoUrl)
                                    }

                                    "call_rejected", "call_ended" -> {
                                        cleanupCall(callViewModel, webRTCClient, lumirVoiceManager)
                                    }

                                    "call_accept" -> {
                                        val sender = json.optString("sender")
                                        if (sender.equals("Lumir", ignoreCase = true)) {
                                            callViewModel.onCallConnected()
                                            lumirVoiceManager.startSession()
                                        }
                                    }

                                    "webrtc_offer" -> {
                                        callViewModel.setIncomingOffer(json.optString("sdp"))
                                    }

                                    "webrtc_answer" -> {
                                        webRTCClient.onRemoteAnswer(json.optString("sdp"))
                                        callViewModel.onCallConnected()
                                    }
                                    "ice_candidate" -> {
                                        webRTCClient.onRemoteIceCandidate(
                                            json.getString("candidate"),
                                            json.getString("sdpMid"),
                                            json.getInt("sdpMLineIndex")
                                        )
                                    }
                                }
                            } catch (e: Exception) {
                                Log.e("CALL_SIGNAL", "Error", e)
                            }
                        }
                        onDispose { chatViewModel.onCallSignal = null }
                    }

                    if (showWelcomeTour && !isAuthenticated) {
                        WelcomeScreen(
                            onFinish = {
                                showWelcomeTour = false
                                settingsManager.setHasSeenOnboarding(true)
                            }
                        )
                    } else if (!isAuthenticated) {
                        AuthScreen(
                            viewModel = authViewModel,
                            onAuthenticated = {},
                            onShowWelcome = { showWelcomeTour = true }
                        )
                    } else {
                        val currentDestination = when {
                            showWelcomeTour -> MainScreenDestination.WELCOME
                            sharedUris.isNotEmpty() || sharedText.value != null -> MainScreenDestination.SHARE
                            callViewModel.callState.value.status != CallStatus.IDLE -> MainScreenDestination.CALL
                            showAbout -> MainScreenDestination.ABOUT
                            showSmbBrowser -> MainScreenDestination.SMB
                            showWebDrop -> MainScreenDestination.WEBDROP
                            showIntraHome -> MainScreenDestination.INTRA_HOME
                            showIptv -> MainScreenDestination.IPTV
                            showSettings -> MainScreenDestination.SETTINGS
                            currentChatReceiver != null -> MainScreenDestination.CHAT
                            else -> MainScreenDestination.CONTACTS
                        }

                        Box(modifier = Modifier.fillMaxSize()) {
                            AnimatedContent(
                                targetState = currentDestination,
                                transitionSpec = {
                                    if (initialState == MainScreenDestination.CONTACTS && targetState != MainScreenDestination.CONTACTS) {
                                        // Forward Navigation (Opening Chat, Settings, SMB, WebDrop, etc.)
                                        (slideInHorizontally(
                                            initialOffsetX = { fullWidth -> (fullWidth * 0.35f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f)
                                        ) + fadeIn(animationSpec = tween(220)))
                                            .togetherWith(
                                                slideOutHorizontally(
                                                    targetOffsetX = { fullWidth -> -(fullWidth * 0.20f).toInt() },
                                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f)
                                                ) + fadeOut(animationSpec = tween(180))
                                            )
                                    } else if (targetState == MainScreenDestination.CONTACTS && initialState != MainScreenDestination.CONTACTS) {
                                        // Backward Navigation (Returning to Contacts)
                                        (slideInHorizontally(
                                            initialOffsetX = { fullWidth -> -(fullWidth * 0.20f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f)
                                        ) + fadeIn(animationSpec = tween(220)))
                                            .togetherWith(
                                                slideOutHorizontally(
                                                    targetOffsetX = { fullWidth -> (fullWidth * 0.35f).toInt() },
                                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f)
                                                ) + fadeOut(animationSpec = tween(180))
                                            )
                                    } else {
                                        // Subscreen to subscreen (e.g. Settings to About)
                                        (slideInHorizontally(
                                            initialOffsetX = { (it * 0.3f).toInt() },
                                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f)
                                        ) + fadeIn(animationSpec = tween(200)))
                                            .togetherWith(
                                                slideOutHorizontally(
                                                    targetOffsetX = { -(it * 0.2f).toInt() },
                                                    animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f)
                                                ) + fadeOut(animationSpec = tween(180))
                                            )
                                    }
                                },
                                label = "MainScreenTransition",
                                modifier = Modifier.fillMaxSize()
                            ) { destination ->
                                when (destination) {
                                    MainScreenDestination.SHARE -> {
                                        ShareScreen(
                                            sharedUris = sharedUris,
                                            sharedText = sharedText.value,
                                            mimeType = sharedMimeType.value,
                                            onBack = {
                                                sharedUris.clear()
                                                sharedText.value = null
                                                sharedMimeType.value = null
                                            },
                                            onSend = { receiver ->
                                                if (sharedText.value != null) {
                                                    chatViewModel.openChat(receiver)
                                                    chatViewModel.inputMessage.value = sharedText.value!!
                                                    chatViewModel.sendMessage(receiver)
                                                    currentChatReceiver = receiver
                                                } else if (sharedUris.isNotEmpty()) {
                                                    val files = sharedUris.mapNotNull { uriToTempFile(this@MainActivity, it) }
                                                    if (files.isNotEmpty()) {
                                                        chatViewModel.openChat(receiver)
                                                        chatViewModel.uploadMultipleFiles(files, receiver)
                                                        currentChatReceiver = receiver
                                                    }
                                                }
                                                sharedUris.clear()
                                                sharedText.value = null
                                                sharedMimeType.value = null
                                            }
                                        )
                                    }

                                    MainScreenDestination.ABOUT -> AboutScreen { showAbout = false }

                                    MainScreenDestination.SMB -> SmbBrowserScreen(
                                        onBack = { showSmbBrowser = false },
                                        onWebDropClick = {
                                            showSmbBrowser = false
                                            showWebDrop = true
                                        }
                                    )

                                    MainScreenDestination.WEBDROP -> WebDropScreen(onBack = { showWebDrop = false })

                                    MainScreenDestination.INTRA_HOME -> IntraHomeScreen(onBack = { showIntraHome = false })

                                    MainScreenDestination.IPTV -> IptvScreen(onBack = { showIptv = false })

                                    MainScreenDestination.WELCOME -> WelcomeScreen(
                                        onFinish = {
                                            showWelcomeTour = false
                                            settingsManager.setHasSeenOnboarding(true)
                                        }
                                    )

                                    MainScreenDestination.SETTINGS -> SettingsScreen(
                                        onLogoutConfirmed = {
                                            authViewModel.logout()
                                            WsManager.disconnect()
                                            val serviceIntent = Intent(this@MainActivity, IntraBackgroundService::class.java)
                                            stopService(serviceIntent)
                                            showSettings = false
                                            currentChatReceiver = null
                                        },
                                        onBack = { showSettings = false },
                                        onNavigateToAbout = { showAbout = true },
                                        onNavigateToWelcome = { showWelcomeTour = true }
                                    )

                                    MainScreenDestination.CALL -> {
                                        val isLumir = callViewModel.callState.value.targetUser.equals("Lumir", ignoreCase = true)
                                        CallScreen(
                                            state = callViewModel.callState.value,
                                            lumirVoiceStatus = if (isLumir) {
                                                when {
                                                    lumirVoiceManager.isListening -> "🎙️ Listening... (Speak now)"
                                                    lumirVoiceManager.isThinking -> "⏳ Thinking (Processing with Node 2)..."
                                                    lumirVoiceManager.isSpeaking -> "🔊 Lumir is Speaking..."
                                                    else -> "🎙️ Tap Mic to Speak"
                                                }
                                            } else null,
                                            lumirSubtitle = if (isLumir) {
                                                if (lumirVoiceManager.isSpeaking || lumirVoiceManager.isThinking) lumirVoiceManager.lumirTranscript
                                                else lumirVoiceManager.userTranscript
                                            } else null,
                                            isListening = if (isLumir) lumirVoiceManager.isListening else false,
                                            isThinking = if (isLumir) lumirVoiceManager.isThinking else false,
                                            isSpeaking = if (isLumir) lumirVoiceManager.isSpeaking else false,

                                            onRejectCall = {
                                                val target = callViewModel.callState.value.targetUser
                                                if (target.isNotEmpty()) {
                                                    val json = JSONObject().apply {
                                                        put("type", "call_rejected")
                                                        put("receiver", target)
                                                    }
                                                    chatViewModel.sendRawSignal(json.toString())
                                                }
                                                cleanupCall(callViewModel, webRTCClient, lumirVoiceManager)
                                            },

                                            onEndCall = {
                                                cleanupCall(callViewModel, webRTCClient, lumirVoiceManager)
                                            },

                                            onAcceptCall = {
                                                val offer = callViewModel.pendingOfferSdp

                                                if (offer == null) {
                                                    Log.w("CALL", "Accept pressed but offer NOT FOUND in ViewModel")
                                                    return@CallScreen
                                                }

                                                ringtoneManager.stop()

                                                webRTCClient.answerCall(
                                                    callViewModel.callState.value.targetUser,
                                                    offer
                                                )
                                                callViewModel.onCallConnected()
                                                proximitySensor.deactivate(true)
                                            },

                                            onToggleMute = {
                                                if (isLumir) {
                                                    if (lumirVoiceManager.isListening) {
                                                        lumirVoiceManager.stopListening()
                                                    } else {
                                                        lumirVoiceManager.startListening()
                                                    }
                                                } else {
                                                    val newMute = !callViewModel.callState.value.isMuted
                                                    webRTCClient.toggleMute(newMute)
                                                    callViewModel.updateMuteState(newMute)
                                                }
                                            },

                                            onToggleSpeaker = {
                                                val newState =
                                                    !callViewModel.callState.value.isSpeakerOn
                                                webRTCClient.toggleSpeaker(newState)
                                                callViewModel.updateSpeakerState(newState)
                                                if (newState) proximitySensor.deactivate(true)
                                                else proximitySensor.activate()
                                            }
                                        )
                                    }

                                    MainScreenDestination.CHAT -> {
                                        val contact = contactViewModel.contacts.find { it.username == currentChatReceiver }
                                        val receiverPhotoUrl = contact?.profilePhoto?.let {
                                            settingsManager.getBaseUrl().removeSuffix("/") + it
                                        }

                                        ChatScreen(
                                            viewModel = chatViewModel,
                                            receiverName = currentChatReceiver ?: "",
                                            receiverPhotoUrl = receiverPhotoUrl,
                                            forwardContacts = contactViewModel.contacts.map { it.username },

                                            onAttachClick = {
                                                currentUploadViewModel = chatViewModel
                                                currentUploadReceiver = currentChatReceiver
                                                filePickerLauncher.launch("*/*")
                                            },

                                            onBackClick = {
                                                chatViewModel.closeChat()
                                                currentChatReceiver = null
                                            },

                                            onStartCall = {
                                                val target = currentChatReceiver ?: return@ChatScreen
                                                val contactItem =
                                                    contactViewModel.contacts.find { it.username == target }

                                                val photo =
                                                    contactItem?.profilePhoto?.let {
                                                        settingsManager.getBaseUrl()
                                                            .removeSuffix("/") + it
                                                    }

                                                if (target.equals("Lumir", ignoreCase = true)) {
                                                    // 🤖 LUMIR AI VOICE CALL
                                                    chatViewModel.sendCallRequest(target)
                                                    callViewModel.onStartOutgoingCall(target, photo)
                                                    callViewModel.onCallConnected()
                                                    lumirVoiceManager.startSession()
                                                    proximitySensor.deactivate(true)
                                                } else {
                                                    // 👤 HUMAN WEBRTC PEER CALL
                                                    chatViewModel.sendCallRequest(target)
                                                    callViewModel.onStartOutgoingCall(target, photo)
                                                    webRTCClient.startCall(target)
                                                    proximitySensor.deactivate(true)
                                                }
                                            }
                                        )
                                    }

                                    MainScreenDestination.CONTACTS -> ContactListScreen(
                                        username = chatViewModel.currentUsername,
                                        typingStatuses = chatViewModel.typingStatuses,
                                        activeChatUser = chatViewModel.activeChatUser,
                                        onChatClick = { currentChatReceiver = it },
                                        onCallClick = { target ->
                                            val contactItem =
                                                contactViewModel.contacts.find { it.username == target }

                                            val photo =
                                                contactItem?.profilePhoto?.let {
                                                    settingsManager.getBaseUrl()
                                                        .removeSuffix("/") + it
                                                }

                                            if (target.equals("Lumir", ignoreCase = true)) {
                                                // 🤖 LUMIR AI VOICE CALL
                                                chatViewModel.sendCallRequest(target)
                                                callViewModel.onStartOutgoingCall(target, photo)
                                                callViewModel.onCallConnected()
                                                lumirVoiceManager.startSession()
                                                proximitySensor.deactivate(true)
                                            } else {
                                                // 👤 HUMAN WEBRTC PEER CALL
                                                chatViewModel.sendCallRequest(target)
                                                callViewModel.onStartOutgoingCall(target, photo)
                                                webRTCClient.startCall(target)
                                                proximitySensor.deactivate(true)
                                            }
                                        },
                                        onSettingsClick = { showSettings = true },
                                        onSmbClick = { showSmbBrowser = true },
                                        onWebDropClick = { showWebDrop = true },
                                        onIntraHomeClick = { showIntraHome = true },
                                        onIptvClick = { showIptv = true }
                                    )
                                }
                            }

                        // 💊 Floating Minimalist Bottom Music Player (Spotify / Apple Music style)
                        MiniPlayerPill(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 12.dp, start = 16.dp, end = 16.dp)
                        )

                        // 💿 Fullscreen Vinyl Player Dialog (Revealed when expanded or on track play)
                        if (IntraAudioPlayerManager.isFullPlayerVisible) {
                            AudioPlayerDialog(
                                onDismiss = { IntraAudioPlayerManager.hideFullPlayer() }
                            )
                        }
                    }
                }
                }
            }
        }

    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val sender = intent?.getStringExtra("incoming_sender")
        val photo = intent?.getStringExtra("incoming_photo")
        if (sender != null) {
            Log.d("MAIN", "🔥 handleIntent: sender=$sender, photo=$photo")
            incomingCallData.value = sender to photo
        }

        // 🎵 Handle "Open With" / ACTION_VIEW for Audio files (from Samsung My Files, Google Files, etc.)
        if (intent?.action == Intent.ACTION_VIEW) {
            val dataUri = intent.data
            val mimeType = intent.type ?: dataUri?.let { contentResolver.getType(it) }
            if (dataUri != null && (mimeType?.startsWith("audio/") == true || intent.scheme in listOf("content", "file"))) {
                var fileName = "Audio Track"
                try {
                    contentResolver.query(dataUri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1 && cursor.moveToFirst()) {
                            fileName = cursor.getString(nameIndex)
                        }
                    }
                } catch (_: Exception) {
                    fileName = dataUri.lastPathSegment ?: "Audio Track"
                }

                Log.d("MAIN", "🎧 Opening external audio file: $fileName ($dataUri)")
                IntraAudioPlayerManager.play(
                    context = applicationContext,
                    url = dataUri.toString(),
                    fileName = fileName
                )
            }
        }

        // Handle Share Intent
        if (intent?.action == Intent.ACTION_SEND) {
            val type = intent.type
            sharedMimeType.value = type

            if (type == "text/plain") {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (text != null) {
                    Log.d("MAIN", "📝 Received share intent for text: $text")
                    sharedText.value = text
                }
            } else if (type != null) {
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
                }
                uri?.let {
                    Log.d("MAIN", "📸 Received share intent for $type: $it")
                    sharedUris.clear()
                    sharedUris.add(it)
                }
            }
        } else if (intent?.action == Intent.ACTION_SEND_MULTIPLE) {
            val type = intent.type
            sharedMimeType.value = type
            val uris = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
            }
            uris?.let {
                Log.d("MAIN", "📸 Received multiple share intent: ${it.size} files")
                sharedUris.clear()
                sharedUris.addAll(it.take(20))
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppState.isForeground = true
    }

    override fun onPause() {
        super.onPause()
        AppState.isForeground = false
    }

    override fun onDestroy() {
        proximitySensor.deactivate(false)
        ringtoneManager.stop()
        super.onDestroy()
    }

    private fun checkAndRequestPermissions() {
        // Runtime permissions were introduced in Android 6.0 (API 23)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return

        val permissions = mutableListOf<String>()

        // Audio for Calls
        permissions.add(android.Manifest.permission.RECORD_AUDIO)

        // Notifications (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        // Storage / Media
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(android.Manifest.permission.READ_MEDIA_IMAGES)
            permissions.add(android.Manifest.permission.READ_MEDIA_VIDEO)
            permissions.add(android.Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            permissions.add(android.Manifest.permission.READ_EXTERNAL_STORAGE)
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                permissions.add(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        val toRequest = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != android.content.pm.PackageManager.PERMISSION_GRANTED
        }

        if (toRequest.isNotEmpty()) {
            Log.d("PERMISSIONS", "Requesting: $toRequest")
            requestPermissionLauncher.launch(toRequest.toTypedArray())
        }
    }

    private fun cleanupCall(
        callViewModel: CallViewModel,
        webRTCClient: WebRTCClient,
        lumirVoiceManager: LumirVoiceCallManager? = null
    ) {
        try {
            lumirVoiceManager?.endSession()
            webRTCClient.endCall()
        } catch (_: Exception) {}
        callViewModel.onCallEnded()
        proximitySensor.deactivate(false)
        ringtoneManager.stop()
    }

    private fun uriToTempFile(context: Context, uri: Uri): File? {
        val resolver = context.contentResolver
        var fileName: String? = null

        resolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) fileName = cursor.getString(index)
            }
        }

        if (fileName == null) fileName = "upload_${System.currentTimeMillis()}"
        val tempFile = File(context.cacheDir, fileName!!)

        return try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    input.copyTo(output)
                }
            }
            tempFile
        } catch (e: Exception) {
            Log.e("MainActivity", "File error", e)
            null
        }
    }

    companion object {
        const val CALL_NOTIFICATION_ID = 1001
    }
}