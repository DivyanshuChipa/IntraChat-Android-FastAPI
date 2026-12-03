package com.example.intra

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Forward
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import com.example.intra.ui.chat.components.DateSeparatorBubble
import com.example.intra.ui.chat.components.formatDateSeparator
import com.example.intra.ui.chat.components.MessageBubble
import com.example.intra.ui.chat.components.MessageInputBar
import com.example.intra.ui.chat.components.TypingIndicatorUI
import kotlinx.coroutines.delay
import androidx.activity.compose.BackHandler

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    receiverName: String,
    receiverPhotoUrl: String? = null,
    forwardContacts: List<String> = emptyList(),
    onAttachClick: () -> Unit,
    onBackClick: () -> Unit,
    onStartCall: () -> Unit,
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val listState = rememberLazyListState()
    var videoUrlToPlay by remember { mutableStateOf<String?>(null) }
    var imageUrlToView by remember { mutableStateOf<String?>(null) }
    var pdfToView by remember { mutableStateOf<Pair<String, String>?>(null) }
    var selectedMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var messageToForward by remember { mutableStateOf<ChatMessage?>(null) }

    // 🔙 System Back Button / Edge Swipe Gesture Handler
    BackHandler {
        when {
            messageToForward != null -> messageToForward = null
            selectedMessage != null -> selectedMessage = null
            videoUrlToPlay != null -> videoUrlToPlay = null
            imageUrlToView != null -> imageUrlToView = null
            pdfToView != null -> pdfToView = null
            else -> onBackClick()
        }
    }

    // Set Status Bar Color
    val view = LocalView.current
    val isDark = isSystemInDarkTheme()
    val backgroundColor = MaterialTheme.colorScheme.background

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as android.app.Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                window.statusBarColor = backgroundColor.toArgb()
                insetsController.isAppearanceLightStatusBars = !isDark
            } else {
                window.statusBarColor = if (isDark) backgroundColor.toArgb() else Color(0xFF6741A8).toArgb()
            }
        }
    }

    // Open / Close chat safely
    LaunchedEffect(receiverName) {
        viewModel.openChat(receiverName)
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.closeChat()
        }
    }

    // 🔥 FIX 1: Auto-scroll on new message
    LaunchedEffect(viewModel.messages.size) {
        if (viewModel.messages.isNotEmpty()) {
            delay(100) // Small delay for smooth animation
            listState.animateScrollToItem(viewModel.messages.size - 1)
        }
    }

    // 🔥 FIX 2: Auto-scroll when typing indicator appears
    val isTyping = viewModel.typingStatuses[receiverName] == true
    LaunchedEffect(isTyping) {
        if (isTyping && viewModel.messages.isNotEmpty()) {
            delay(100)
            listState.animateScrollToItem(viewModel.messages.size) // Scroll to typing indicator
        }
    }

    if (videoUrlToPlay != null) {
        VideoPlayerDialog(
            videoUrl = videoUrlToPlay!!,
            onDismiss = { videoUrlToPlay = null }
        )
    }

    // 👈 YE CODE ADD HUA:
    if (imageUrlToView != null) {
        ImageViewerDialog(
            imageUrl = imageUrlToView!!,
            onDismiss = { imageUrlToView = null }
        )
    }



    pdfToView?.let { pdf ->
        PdfViewerDialog(
            pdfUrl = pdf.first,
            fileName = pdf.second,
            onDismiss = { pdfToView = null }
        )
    }

    if (messageToForward != null) {
        ShareScreen(
            forwardMessage = messageToForward,
            onBack = { messageToForward = null },
            onSend = { targetUser ->
                viewModel.forwardMessage(messageToForward!!, targetUser)
                Toast.makeText(context, "Forwarded to $targetUser", Toast.LENGTH_SHORT).show()
                messageToForward = null
                selectedMessage = null
            }
        )
        return
    }

    Scaffold(
        topBar = {
            if (selectedMessage != null) {
                TopAppBar(
                    title = { Text("1 selected", fontSize = 18.sp) },
                    navigationIcon = {
                        IconButton(onClick = { selectedMessage = null }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel selection")
                        }
                    },
                    actions = {
                        val activeMsg = selectedMessage!!
                        if (activeMsg.text.isNotBlank() && activeMsg.type != "file") {
                            IconButton(onClick = {
                                clipboardManager.setText(AnnotatedString(activeMsg.text))
                                Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
                                selectedMessage = null
                            }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy")
                            }
                        }
                        IconButton(onClick = {
                            messageToForward = activeMsg
                            selectedMessage = null
                        }) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_forward_message),
                                contentDescription = "Forward"
                            )
                        }
                        IconButton(onClick = {
                            viewModel.deleteMessage(activeMsg)
                            Toast.makeText(context, "Deleted", Toast.LENGTH_SHORT).show()
                            selectedMessage = null
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete")
                        }
                    }
                )
            } else {
                TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Avatar Photo in TopBar
                        val isReceiverOnline = receiverName == "Lumir" || viewModel.onlineUsers.value.contains(receiverName)
                        val avatarBg = if (isDark) Color(0xFF2A2B33) else Color(0xFFEDE7F6)
                        Box(modifier = Modifier.size(40.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(avatarBg, CircleShape)
                                    .clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                            if (receiverPhotoUrl != null) {
                                AsyncImage(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(receiverPhotoUrl)
                                        .crossfade(true)
                                        .diskCachePolicy(CachePolicy.ENABLED) //COIL SE TEMP MAI DALNE KELIYE HAI BC😈😈😈
                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                        .build(),
                                    contentDescription = "Profile Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                // Fallback Icons
                                when (receiverName) {
                                    "Family Group" -> Icon(
                                        imageVector = Icons.Filled.Group,
                                        contentDescription = null,
                                        tint = Color(0xFF25BB4B),
                                        modifier = Modifier.size(24.dp)
                                    )
                                    "Lumir" -> Icon(
                                        painter = painterResource(id = R.drawable.lumir7),
                                        contentDescription = null,
                                        tint = Color.Unspecified,
                                        modifier = Modifier.fillMaxSize().padding(1.dp)
                                    )
                                    else -> Icon(
                                        imageVector = Icons.Filled.Person,
                                        contentDescription = null,
                                        tint = Color(0xFFB39DDB),
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            }

                            if (isReceiverOnline && receiverName != "Family Group") {
                                Box(
                                    modifier = Modifier
                                        .size(15.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(2.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E))
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        // Username and Status Column
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = receiverName,
                                fontSize = 16.sp,
                                lineHeight = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            val isTyping = viewModel.typingStatuses[receiverName] == true
                            Text(
                                text = when {
                                    isTyping -> "typing..."
                                    receiverName == "Family Group" -> viewModel.connectionStatus.value
                                    isReceiverOnline -> "Online"
                                    else -> "Offline"
                                },
                                fontSize = 12.sp,
                                lineHeight = 14.sp,
                                color = if (isTyping || (isReceiverOnline && receiverName != "Family Group")) Color(0xFF22C55E) else Color.Gray
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onStartCall) {
                        Icon(
                            imageVector = Icons.Default.Call,
                            contentDescription = "Call"
                        )
                    }
                }
            )
            }
        },
        bottomBar = {
            MessageInputBar(
                viewModel = viewModel,
                receiverName = receiverName,
                onAttachClick = onAttachClick
            )
        }
    ) { padding ->
        val chatContext = LocalContext.current
        val chatSettings = remember { SettingsManager(chatContext) }
        val isWallpaperEnabled = remember { chatSettings.isChatWallpaperEnabled() }
        val wallpaperType = remember { chatSettings.getChatWallpaperType() }
        val wallpaperDim = remember { chatSettings.getChatWallpaperDim() }
        val isDarkChat = isSystemInDarkTheme()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (isWallpaperEnabled) {
                val wallpaperData: Any? = if (wallpaperType == "custom") {
                    val customFile = java.io.File(chatContext.filesDir, "chat_wallpaper_custom.jpg")
                    if (customFile.exists()) customFile else R.drawable.converted_image_purple_sky_with_moon
                } else {
                    R.drawable.converted_image_purple_sky_with_moon
                }

                AsyncImage(
                    model = ImageRequest.Builder(chatContext)
                        .data(wallpaperData)
                        .crossfade(false)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Adaptive contrast scrim (Zero GPU blur overhead)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            (if (isDarkChat) Color.Black else Color.White).copy(alpha = wallpaperDim)
                        )
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Bottom,
                contentPadding = PaddingValues(
                    start = 8.dp,
                    end = 8.dp,
                    bottom = 8.dp,
                    top = 8.dp
                )
            ) {
                items(viewModel.messages.size) { index ->
                    val msg = viewModel.messages[index]
                    val previousMsg = if (index > 0) viewModel.messages[index - 1] else null

                    val currentDateStr = formatDateSeparator(msg.timestamp ?: 0L)
                    val previousDateStr = previousMsg?.let { formatDateSeparator(it.timestamp ?: 0L) }

                    if (currentDateStr != previousDateStr) {
                        DateSeparatorBubble(dateStr = currentDateStr)
                    }

                    MessageBubble(
                        message = msg,
                        isSelected = selectedMessage == msg,
                        onVideoClick = { url -> videoUrlToPlay = url },
                        onImageClick = { url -> imageUrlToView = url },
                        onAudioClick = { url, name -> IntraAudioPlayerManager.play(context, url, name) },
                        onPdfClick = { url, name -> pdfToView = Pair(url, name) },
                        onOptionSelected = { cmd -> viewModel.sendOptionCommand(receiverName, cmd) },
                        onForwardClick = { messageToForward = it },
                        onLongClick = { selectedMessage = if (selectedMessage == it) null else it },
                        onBubbleClick = {
                            if (selectedMessage != null) {
                                selectedMessage = if (selectedMessage == it) null else it
                            }
                        }
                    )
                }

                if (isTyping) {
                    item {
                        TypingIndicatorUI(receiverName)
                    }
                }
            }
        }
    }
}
