package com.example.intra

import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch

data class OnboardingSlide(
    @DrawableRes val imageRes: Int,
    val badge: String,
    val title: String,
    val description: String,
    val accentColor: Color,
    val actionLabel: String? = null,
    val actionUrl: String? = null
)

@Composable
fun WelcomeScreen(
    onFinish: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val uriHandler = LocalUriHandler.current
    val view = LocalView.current

    val bgColor = if (isDark) Color(0xFF0D0B18) else Color(0xFFFAF7FF)
    val bgGradient = if (isDark) {
        Brush.verticalGradient(listOf(Color(0xFF0D0B18), Color(0xFF140D26), Color(0xFF0A0814)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFAF7FF), Color(0xFFF3EBFF), Color(0xFFFAF7FF)))
    }
    val titleColor = if (isDark) Color.White else Color(0xFF1A1426)
    val descColor = if (isDark) Color(0xFFC7C2DD) else Color(0xFF534B66)
    val mutedColor = if (isDark) Color(0xFF8B88A0) else Color(0xFF7B7391)
    val inactiveDotColor = if (isDark) Color(0xFF3B3252) else Color(0xFFD6CBEB)

    // Sync Status Bar with Light/Dark theme
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                window.statusBarColor = bgColor.toArgb()
                insetsController.isAppearanceLightStatusBars = !isDark
            } else {
                window.statusBarColor = if (isDark) bgColor.toArgb() else Color(0xFF6741A8).toArgb()
            }
        }
    }

    val slides = remember(isDark) {
        listOf(
            OnboardingSlide(
                imageRes = R.drawable.converted_welcome_lumir_namaste,
                badge = "NAMASTE & WELCOME",
                title = "Meet Lumir!",
                description = "Your personal offline cloud assistant. Chat, share files, and stream media instantly without touching the internet.",
                accentColor = if (isDark) Color(0xFFB026FF) else Color(0xFF7A00FF)
            ),
            OnboardingSlide(
                imageRes = R.drawable.converted_welcome_lumir_server,
                badge = "STEP 1: ZERO-CONFIG SERVER",
                title = "Start IntraServer",
                description = "Download and run IntraServer on your PC, laptop, or Android device. All your data stays 100% inside your local network.",
                accentColor = Color(0xFF6741A8),
                actionLabel = "Download IntraServer",
                actionUrl = "https://intra-cloud.example.com/download" // Dummy link for website
            ),
            OnboardingSlide(
                imageRes = R.drawable.converted_welcome_lumir_wifi,
                badge = "STEP 2: HOME & OFFICE WI-FI",
                title = "Connect Server & Device to Wi-Fi",
                description = "Connect your server and phone to your home or office Wi-Fi (JioFiber, Airtel, BSNL router, or hotspot).",
                accentColor = if (isDark) Color(0xFF00E5FF) else Color(0xFF0097A7)
            ),
            OnboardingSlide(
                imageRes = R.drawable.converted_welcome_lumir_ready,
                badge = "STEP 3: READY TO GO",
                title = "Auto-Discovery & Enjoy!",
                description = "Intra automatically discovers your server in seconds. No complex IP setup required. Tap Get Started to begin!",
                accentColor = if (isDark) Color(0xFF00E676) else Color(0xFF00A854)
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val coroutineScope = rememberCoroutineScope()
    val isLastPage = pagerState.currentPage == slides.size - 1

    BackHandler {
        if (pagerState.currentPage > 0) {
            coroutineScope.launch {
                pagerState.animateScrollToPage(pagerState.currentPage - 1)
            }
        } else {
            onFinish()
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = bgColor
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgGradient)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // --- TOP BAR (Logo & Skip Button) ---
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Brand Tag
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF00E5FF))
                        )
                        Text(
                            text = "INTRA LOCAL CLOUD",
                            color = mutedColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                    }

                    // Skip Button
                    AnimatedVisibility(
                        visible = !isLastPage,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Text(
                            text = "Skip",
                            color = descColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onFinish() }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // --- HORIZONTAL PAGER (Mascot & Content) ---
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { pageIndex ->
                    val slide = slides[pageIndex]

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // 🤖 MASCOT ARTWORK WITH SOFT CYBER GLOW
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .aspectRatio(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            // Soft radial glow aura behind mascot
                            Box(
                                modifier = Modifier
                                    .size(240.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                slide.accentColor.copy(alpha = 0.22f),
                                                Color(0xFF7A00FF).copy(alpha = 0.08f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )

                            // High-Res 1:1 Transparent Lumir WebP
                            Image(
                                painter = painterResource(id = slide.imageRes),
                                contentDescription = slide.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // BADGE CHIP
                        Surface(
                            shape = CircleShape,
                            color = slide.accentColor.copy(alpha = 0.15f),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                slide.accentColor.copy(alpha = 0.40f)
                            )
                        ) {
                            Text(
                                text = slide.badge,
                                color = slide.accentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // TITLE
                        Text(
                            text = slide.title,
                            color = titleColor,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center,
                            letterSpacing = (-0.5).sp
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // DESCRIPTION
                        Text(
                            text = slide.description,
                            color = descColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )

                        // OPTIONAL ACTION LINK BUTTON (e.g. Step 1 Website Download)
                        if (slide.actionLabel != null && slide.actionUrl != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = {
                                    try {
                                        uriHandler.openUri(slide.actionUrl)
                                    } catch (_: Exception) { }
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, slide.accentColor.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = slide.accentColor
                                ),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Download,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = slide.actionLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // --- BOTTOM NAVIGATION (Dots & Action Button) ---
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Animated Page Indicators (Dots)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(slides.size) { index ->
                            val isSelected = pagerState.currentPage == index
                            val dotWidth by animateDpAsState(
                                targetValue = if (isSelected) 28.dp else 8.dp,
                                animationSpec = tween(durationMillis = 260),
                                label = "dotWidth"
                            )
                            val dotColor = if (isSelected) Color(0xFF9D4EDD) else inactiveDotColor

                            Box(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(dotWidth)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .clickable {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(index)
                                        }
                                    }
                            )
                        }
                    }

                    // Bottom Next / Get Started Button
                    Button(
                        onClick = {
                            if (isLastPage) {
                                onFinish()
                            } else {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                        shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent
                        ),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        if (isLastPage) {
                                            listOf(Color(0xFF7A00FF), Color(0xFF00C9FF))
                                        } else {
                                            listOf(Color(0xFF6741A8), Color(0xFF9D4EDD))
                                        }
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isLastPage) "Get Started" else "Next",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Icon(
                                    imageVector = if (isLastPage) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
