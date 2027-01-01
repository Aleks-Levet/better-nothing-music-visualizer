package com.better.nothing.music.vizualizer.ui.SecondaryScreens

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ScreenShare
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.ui.ExpressiveCard
import com.better.nothing.music.vizualizer.ui.ExpressiveSlider
import com.better.nothing.music.vizualizer.ui.LinkCard
import com.better.nothing.music.vizualizer.ui.LocalUIAmplitude
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.secondaryScreenTopInset
import kotlinx.coroutines.launch

@Composable
fun WelcomeTourScreen(
    viewModel: MainViewModel,
    onDismiss: () -> Unit
) {
    // 6 pages total: 5 tour content pages (0..4) + 1 final invisible/transparent page (5) for smooth swipe exit
    val pagerState = rememberPagerState(pageCount = { 6 })
    val coroutineScope = rememberCoroutineScope()

    // Smoothly dismiss when user reaches the transparent exit page (index 5)
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage >= 5) {
            onDismiss()
        }
    }

    // Smooth intro animation for the splash icon on Page 0
    var startIntroAnimation by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        startIntroAnimation = true
    }

    val iconOffsetY by animateFloatAsState(
        targetValue = if (startIntroAnimation) 0f else 220f,
        animationSpec = tween(durationMillis = 850, easing = EaseOutCubic),
        label = "icon_offset_y"
    )

    val iconScaleAnim by animateFloatAsState(
        targetValue = if (startIntroAnimation) 1f else 1.35f,
        animationSpec = tween(durationMillis = 850, easing = EaseOutCubic),
        label = "icon_scale"
    )

    // Wave animation for page 1 sliders
    val infiniteTransition = rememberInfiniteTransition(label = "wave_sliders")
    val time by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_time"
    )

    var sliderValues by remember { mutableStateOf(floatArrayOf(0.2f, 0.4f, 0.6f, 0.8f, 0.5f)) }
    var isDragging by remember { mutableStateOf(booleanArrayOf(false, false, false, false, false)) }

    LaunchedEffect(time) {
        val newValues = sliderValues.copyOf()
        var updated = false
        for (i in 0..4) {
            if (!isDragging[i]) {
                val wave = (kotlin.math.sin(time.toDouble() + i * 0.7).toFloat() + 1f) / 2f
                newValues[i] = wave
                updated = true
            }
        }
        if (updated) {
            sliderValues = newValues
        }
    }

    // Smooth fade out when swiping from the last content page to the exit page
    val tourAlpha = when {
        pagerState.currentPage < 4 -> 1f
        pagerState.currentPage == 4 -> (1f - pagerState.currentPageOffsetFraction.coerceAtLeast(0f)).coerceIn(0f, 1f)
        else -> 0f
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = tourAlpha },
        color = MaterialTheme.colorScheme.background
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { page -> page }
            ) { page ->
                val scrollState = rememberScrollState()
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            // Exact rotation and scale page transition as in main pager
                            val pageOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                            val absOffset = pageOffset.coerceIn(-1f, 1f).let { kotlin.math.abs(it) }
                            val fraction = 1f - absOffset

                            val scale = 0.9f + (1f - 0.9f) * fraction
                            scaleX = scale
                            scaleY = scale
                            alpha = fraction

                            val maxRotation = 3f
                            val rotationAmount = maxRotation * (1f - fraction)
                            rotationZ = if (pageOffset > 0) -rotationAmount else rotationAmount
                        }
                ) {
                    when (page) {
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 32.dp)
                                    .verticalScroll(scrollState),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Spacer(modifier = Modifier.secondaryScreenTopInset())
                                Spacer(modifier = Modifier.height(24.dp))

                                // Page 0: Splash icon with smooth slide/scale intro + Welcome message
                                Box(
                                    modifier = Modifier
                                        .graphicsLayer {
                                            translationY = iconOffsetY
                                            scaleX = iconScaleAnim
                                            scaleY = iconScaleAnim
                                        }
                                        .size(110.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.ic_splash_icon),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                }

                                Spacer(modifier = Modifier.height(32.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_welcome),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_welcome_subtitle),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_intro),
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                )

                                Spacer(modifier = Modifier.height(24.dp))

                                ExpressiveCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = stringResource(R.string.welcome_tour_backup_prompt),
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        BackupRestoreControls(
                                            viewModel = viewModel,
                                            includeExport = false,
                                            onImportSuccess = onDismiss
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(100.dp))
                            }
                        }
                        1 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 20.dp)
                                    .verticalScroll(scrollState),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Spacer(modifier = Modifier.secondaryScreenTopInset())
                                Spacer(modifier = Modifier.height(12.dp))

                                // Page 1: compact, directly displayed slider wave
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    for (i in 0..4) {
                                        ExpressiveSlider(
                                            value = sliderValues[i],
                                            onValueChange = { newVal ->
                                                val newDrag = isDragging.copyOf()
                                                newDrag[i] = true
                                                isDragging = newDrag

                                                val newVals = sliderValues.copyOf()
                                                newVals[i] = newVal
                                                sliderValues = newVals
                                            },
                                            valueRange = 0f..1f,
                                            animateValueChanges = false,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_sliders_title),
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_sliders_body),
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                                )

                                Spacer(modifier = Modifier.height(100.dp))
                            }
                        }
                        2 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 32.dp)
                                    .verticalScroll(scrollState),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Spacer(modifier = Modifier.secondaryScreenTopInset())
                                Spacer(modifier = Modifier.height(24.dp))

                                // Page 2: Media-projection explanation and compatibility notice
                                Icon(
                                    imageVector = Icons.Default.Cast,
                                    contentDescription = null,
                                    modifier = Modifier.size(80.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_media_projection_title),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_media_projection_body_1),
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_media_projection_body_spotify),
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.secondary
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_media_projection_body_3),
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                )

                                Spacer(modifier = Modifier.height(100.dp))
                            }
                        }
                        3 -> {
                            val uriHandler = LocalUriHandler.current
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 32.dp)
                                    .verticalScroll(scrollState),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Spacer(modifier = Modifier.secondaryScreenTopInset())
                                Spacer(modifier = Modifier.height(24.dp))

                                // Page 3: Discord promotion with big discord icon
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_discord),
                                    contentDescription = null,
                                    modifier = Modifier.size(80.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_discord_title),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_discord_body),
                                    style = MaterialTheme.typography.bodyLarge,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f)
                                )

                                Spacer(modifier = Modifier.height(24.dp))

                                LinkCard(
                                    icon = ImageVector.vectorResource(id = R.drawable.ic_discord),
                                    title = stringResource(R.string.welcome_tour_discord_button),
                                    onClick = {
                                        viewModel.markDiscordClicked()
                                        uriHandler.openUri("https://discord.gg/h7DYNttc8K")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                LinkCard(
                                    icon = Icons.Default.Language,
                                    title = stringResource(R.string.welcome_tour_translate_title),
                                    subtitle = stringResource(R.string.welcome_tour_translate_subtitle),
                                    onClick = {
                                        viewModel.markDiscordClicked()
                                        uriHandler.openUri("https://discord.gg/h7DYNttc8K")
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.height(100.dp))
                            }
                        }
                        4 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 32.dp)
                                    .verticalScroll(scrollState),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Spacer(modifier = Modifier.secondaryScreenTopInset())
                                Spacer(modifier = Modifier.height(24.dp))

                                Surface(
                                    modifier = Modifier.size(72.dp),
                                    shape = RoundedCornerShape(24.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.padding(16.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }

                                Spacer(modifier = Modifier.height(20.dp))

                                Text(
                                    text = stringResource(R.string.welcome_tour_getting_started_title),
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    color = MaterialTheme.colorScheme.onBackground
                                )

                                Spacer(modifier = Modifier.height(20.dp))

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    QuickStartStep(
                                        number = "1",
                                        title = stringResource(R.string.welcome_tour_step_audio_title),
                                        body = stringResource(R.string.welcome_tour_step_audio_body)
                                    )
                                    QuickStartStep(
                                        number = "2",
                                        title = stringResource(R.string.welcome_tour_step_allow_title),
                                        body = stringResource(R.string.welcome_tour_step_allow_body)
                                    )
                                    QuickStartStep(
                                        number = "3",
                                        title = stringResource(R.string.welcome_tour_step_play_title),
                                        body = stringResource(R.string.welcome_tour_step_play_body)
                                    )
                                }

                                Spacer(modifier = Modifier.height(100.dp))
                            }
                        }
                        5 -> {
                            // Transparent / invisible exit page
                            Box(modifier = Modifier.fillMaxSize())
                        }
                    }
                }
            }

            // Contained top bar with page indicators and skip button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .statusBarsPadding()
                    .padding(top = 8.dp)
                    .align(Alignment.TopCenter),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Page indicator dots (5 dots for the 5 content pages)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(5) { index ->
                            val isSelected = pagerState.currentPage.coerceAtMost(4) == index
                            val width by animateDpAsState(
                                targetValue = if (isSelected) 24.dp else 8.dp,
                                label = "indicator_width"
                            )
                            Surface(
                                modifier = Modifier
                                    .height(8.dp)
                                    .width(width),
                                shape = RoundedCornerShape(4.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                            ) {}
                        }
                    }

                    FilledTonalButton(
                        onClick = onDismiss,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.welcome_tour_skip),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Bottom action buttons / FABs styled identically to StartStopButton
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .align(Alignment.BottomCenter)
            ) {
                // Bottom left: Back / last page button (when page != 0 and page < 5)
                if (pagerState.currentPage > 0 && pagerState.currentPage < 5) {
                    TourActionButton(
                        text = stringResource(R.string.back),
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        },
                        isPrimary = false,
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }

                // Bottom right: Next / Finish FAB
                if (pagerState.currentPage < 5) {
                    val isLastPage = pagerState.currentPage == 4
                    TourActionButton(
                        text = stringResource(if (isLastPage) R.string.finish else R.string.notification_action_next),
                        icon = Icons.AutoMirrored.Filled.ArrowForward,
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage + 1)
                            }
                        },
                        isPrimary = true,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickStartStep(
    number: String,
    title: String,
    body: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(32.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(number, fontWeight = FontWeight.Bold)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun TourActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPrimary: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val view = LocalView.current
    val uiAmp = LocalUIAmplitude.current

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "tour_button_scale"
    )

    val fabElevationTarget = if (isHovered) 25.dp else 8.dp
    val animatedFabElevation by animateDpAsState(
        targetValue = fabElevationTarget,
        animationSpec = tween(300),
        label = "tour_fab_elevation"
    )

    val containerColor = if (isPrimary) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant
    val contentColor = if (isPrimary) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        contentAlignment = Alignment.Center
    ) {
        FloatingActionButton(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
                onClick()
            },
            interactionSource = interactionSource,
            shape = RoundedCornerShape((18 + (uiAmp - 1) * 60).dp),
            modifier = Modifier
                .height(60.dp)
                .widthIn(min = 130.dp),
            containerColor = containerColor,
            contentColor = contentColor,
            elevation = FloatingActionButtonDefaults.elevation(
                defaultElevation = animatedFabElevation,
                pressedElevation = animatedFabElevation,
                hoveredElevation = animatedFabElevation,
                focusedElevation = animatedFabElevation
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon == Icons.AutoMirrored.Filled.ArrowBack) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = text.uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = text.uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    )
                }
            }
        }
    }
}
