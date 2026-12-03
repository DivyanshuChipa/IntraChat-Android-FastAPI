package com.example.intra

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import kotlin.math.abs

@Composable
fun ImageViewerDialog(
    imageUrl: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false // Compose 1.5+ mein Dialog ko true edge-to-edge banata hai
        )
    ) {
        val view = LocalView.current
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window

        DisposableEffect(dialogWindow) {
            val window = dialogWindow
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT

                // Dialog ke khud ke window par white status bar icons set karein
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }

            onDispose {}
        }

        val context = LocalContext.current
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        var showControls by remember { mutableStateOf(true) }
        var dismissalOffset by remember { mutableFloatStateOf(0f) }

        val isDark = isSystemInDarkTheme()
        val pillBg = if (isDark) Color(0xFF1C1C1E).copy(alpha = 0.75f) else Color.White.copy(alpha = 0.82f)
        val pillBorder = if (isDark) Color.White.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.12f)
        val iconTint = if (isDark) Color.White else Color(0xFF121212)

        BackHandler(onBack = onDismiss)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (abs(dismissalOffset) > 100) 0.8f else 1f))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            if (scale > 1f) {
                                scale = 1f
                                offset = Offset.Zero
                                dismissalOffset = 0f
                            } else {
                                scale = 2.5f
                            }
                        },
                        onTap = { showControls = !showControls }
                    )
                }
        ) {
            // 1. Image Viewer with Zoom & Pan
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { translationY = dismissalOffset }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            do {
                                val event = awaitPointerEvent()
                            } while (event.changes.any { it.pressed })

                            // Gesture Released
                            if (scale == 1f && abs(dismissalOffset) > 200f) {
                                onDismiss()
                            } else {
                                dismissalOffset = 0f
                            }
                        }
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            if (scale == 1f && zoom == 1f) {
                                // Pan only, no zoom -> Swipe Dismiss
                                dismissalOffset += pan.y
                            } else {
                                // Zooming or Panning while zoomed
                                dismissalOffset = 0f
                                scale = (scale * zoom).coerceIn(1f, 5f)
                                if (scale > 1f) {
                                    val maxTranslateX = (size.width * (scale - 1)) / 2
                                    val maxTranslateY = (size.height * (scale - 1)) / 2
                                    offset = Offset(
                                        (offset.x + pan.x).coerceIn(-maxTranslateX, maxTranslateX),
                                        (offset.y + pan.y).coerceIn(-maxTranslateY, maxTranslateY)
                                    )
                                } else {
                                    offset = Offset.Zero
                                }
                            }
                        }
                    }
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = "Full screen image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }

            // 2. Control Buttons Overlay (Floating Frosted Glass Pills)
            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.55f),
                                    Color.Transparent
                                )
                            )
                        )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .displayCutoutPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // CLOSE BUTTON (Frosted Glass Pill)
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(42.dp)
                                .background(pillBg, CircleShape)
                                .border(1.dp, pillBorder, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Close",
                                tint = iconTint,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // RIGHT ACTION GROUP (Single Unified Frosted Pill — iOS/Modern Android Style)
                        Row(
                            modifier = Modifier
                                .background(pillBg, CircleShape)
                                .border(1.dp, pillBorder, CircleShape)
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { shareImageLink(context, imageUrl) },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share",
                                    tint = iconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            // Subtle divider between Share & Download
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(20.dp)
                                    .background(pillBorder)
                            )

                            IconButton(
                                onClick = { downloadImage(context, imageUrl) },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = "Download",
                                    tint = iconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

fun shareImageLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }
    context.startActivity(Intent.createChooser(intent, "Share Image via"))
}

// Helper Function: Download Logic (Direct LAN via IntraDownloader or Local Cache Copy)
fun downloadImage(context: Context, url: String) {
    if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
        // Direct LAN HTTP streaming URL (jaise WebDAV / IntraDrive / WebDrop)
        IntraDownloader.downloadMedia(context, url, isVideo = false)
    } else {
        // Local temporary file path (jaise SMB cache se save karna)
        try {
            val srcFile = java.io.File(url)
            val downloadsDir = android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS)
            val intraDir = java.io.File(downloadsDir, "Intra").apply { if (!exists()) mkdirs() }
            val cleanName = srcFile.name.removePrefix("network_temp_")
            val destFile = java.io.File(intraDir, cleanName)
            srcFile.copyTo(destFile, overwrite = true)
            android.media.MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), null, null)
            Toast.makeText(context, "Saved to Downloads/Intra! 📁", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "Save failed: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }
}
