@file:OptIn(ExperimentalMaterial3Api::class)

package com.better.nothing.music.vizualizer.ui

import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import com.better.nothing.music.vizualizer.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds
import android.graphics.Path as AndroidPath

// Linear position (0..1) to Logarithmic Frequency (20..2000)
fun lerpLog(value: Float, min: Float, max: Float): Float {
    val logMin = ln(min)
    val logMax = ln(max)
    return exp(logMin + (logMax - logMin) * value)
}

// Logarithmic Frequency (20..2000) back to Linear position (0..1)
fun invLerpLog(freq: Float, min: Float, max: Float): Float {
    val logMin = ln(min)
    val logMax = ln(max)
    return (ln(freq) - logMin) / (logMax - logMin)
}

@Composable
fun MorphingPolygon(
    isBeatDetected: Boolean,
    amplitude: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "polygonRotation")
    val baseRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "baseRotation"
    )

    val polygonBase = remember {
        RoundedPolygon.star(
            numVerticesPerRadius = 12,
            innerRadius = 0.85f,
            rounding = CornerRounding(0.2f)
        )
    }

    var sourcePoly by remember { mutableStateOf(polygonBase) }
    var targetPoly by remember { mutableStateOf(polygonBase) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(isBeatDetected) {
        if (isBeatDetected) {
            sourcePoly = targetPoly
            targetPoly = RoundedPolygon.star(
                numVerticesPerRadius = (3..24).random(),
                innerRadius = (25..85).random() / 100f,
                rounding = CornerRounding((4..20).random() / 100f)
            )
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
    }

    // Smooth amplitude to avoid jitter, but kept responsive
    val animatedAmplitude by animateFloatAsState(
        targetValue = amplitude.coerceAtMost(1.2f),
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "animatedAmplitude"
    )

    val morph = remember(sourcePoly, targetPoly) {
        Morph(sourcePoly, targetPoly)
    }

    val path = remember { AndroidPath() }
    val composePath = remember { AndroidPath().asComposePath() }
    val matrix = remember { Matrix() }

    Canvas(modifier = modifier) {
        val size = size.minDimension
        // Base scale 0.15 + up to 0.85 from amplitude
        val scale = size * (0.15f + (animatedAmplitude * 0.7f))
        
        path.reset()
        matrix.reset()
        matrix.scale(scale, scale)
        matrix.translate(size / (2 * scale), size / (2 * scale))
        
        morph.toPath(progress.value, path)
        // Note: asComposePath() usually wraps the same underlying object, 
        // but we need to ensure the transformation is applied correctly.
        val currentComposePath = path.asComposePath()
        currentComposePath.transform(matrix)

        rotate(baseRotation) {
            drawPath(
                path = currentComposePath,
                color = color,
                style = Fill
            )
        }
    }
}

@Composable
fun ExpressiveSplitButton(
    modifier: Modifier = Modifier,
    primaryText: String,
    primaryIcon: ImageVector,
    onPrimaryClick: () -> Unit,
    secondaryText: String,
    secondaryIcon: ImageVector,
    onSecondaryClick: () -> Unit,
    enabled: Boolean = true
) {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current

    val primaryInteraction = remember { MutableInteractionSource() }
    val isPrimaryHovered by primaryInteraction.collectIsHoveredAsState()
    val primaryElevation by animateDpAsState(
        targetValue = if (isPrimaryHovered && enabled) 8.dp else 0.dp,
        animationSpec = tween(300),
        label = "splitPrimaryElevation"
    )

    val secondaryInteraction = remember { MutableInteractionSource() }
    val isSecondaryHovered by secondaryInteraction.collectIsHoveredAsState()
    val secondaryElevation by animateDpAsState(
        targetValue = if (isSecondaryHovered && enabled) 8.dp else 0.dp,
        animationSpec = tween(300),
        label = "splitSecondaryElevation"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(
                color = MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.3f),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Primary Action
        Surface(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
                onPrimaryClick()
            },
            enabled = enabled,
            interactionSource = primaryInteraction,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shadowElevation = primaryElevation,
            modifier = Modifier.weight(2f).fillMaxHeight()
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(primaryIcon, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(12.dp))
                Text(primaryText, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
        }

        // Secondary Action
        Surface(
            onClick = {
                view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                onSecondaryClick()
            },
            enabled = enabled,
            interactionSource = secondaryInteraction,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceBright,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            shadowElevation = secondaryElevation,
            modifier = Modifier.weight(1f).fillMaxHeight()
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(secondaryIcon, null, modifier = Modifier.size(20.dp))
                if (secondaryText.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Text(secondaryText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowRowScope.OptionTile(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    maxLines: Int = 2,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current

    // This state controls the weight expansion explicitly
    var isWeightExpanded by remember { mutableStateOf(false) }

    // Guaranteeing a minimum 120ms animation window
    LaunchedEffect(interactionSource) {
        var pressStartTime = 0L

        interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressStartTime = SystemClock.elapsedRealtime()
                    view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                    isWeightExpanded = true
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    val elapsed = SystemClock.elapsedRealtime() - pressStartTime
                    val remainingFloorDelay = 150L - elapsed

                    // If the finger was released before 120ms, hold it open
                    if (remainingFloorDelay > 0) {
                        delay(remainingFloorDelay.milliseconds)
                    }
                    isWeightExpanded = false
                    view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
                }
            }
        }
    }

    // Color States - Base them on selection OR active expansion animation
    val isEffectivelySelected = (isSelected || isWeightExpanded) && enabled
    val backgroundColor by animateColorAsState(
        if (!enabled) MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.5f)
        else if (isEffectivelySelected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.surfaceBright,
        label = "backgroundColor"
    )
    val contentColor by animateColorAsState(
        if (!enabled) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        else if (isEffectivelySelected) MaterialTheme.colorScheme.onPrimary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "contentColor"
    )

    // Corner Radius Animation
    val targetRadius = if (isSelected && enabled) 32.dp else 20.dp
    val animatedRadius by animateDpAsState(
        targetValue = targetRadius,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "cornerRadius"
    )

    val isHovered by interactionSource.collectIsHoveredAsState()
    val tileShadowTarget = if (isHovered && enabled) 8.dp else 0.dp
    val animatedTileShadow by animateDpAsState(
        targetValue = tileShadowTarget,
        animationSpec = tween(300),
        label = "optionTileShadow"
    )

    // Weight Animation using the managed isWeightExpanded state
    val targetWeight = if ((isWeightExpanded || isHovered) && enabled) 1.2f else 1f
    val animatedWeight by animateFloatAsState(
        targetValue = targetWeight,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "weight"
    )

    Surface(
        onClick = if (enabled) {
            {
                onClick()
            }
        } else ({}),
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(animatedRadius),
        color = backgroundColor,
        contentColor = contentColor,
        shadowElevation = animatedTileShadow,
        modifier = modifier
            .weight(animatedWeight)
            .height(64.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val style = MaterialTheme.typography.labelSmall
            var marqueeActive by remember(label, style, isSelected, enabled, maxLines) {
                mutableStateOf(false)
            }

            Icon(icon, contentDescription = null, modifier = Modifier.size(25.dp))
            Text(
                text = label,
                style = style,
                fontWeight = if (isSelected && enabled) FontWeight.Bold else FontWeight.Medium,
                maxLines = if (marqueeActive) 1 else maxLines,
                onTextLayout = {
                    if (it.didOverflowHeight && !marqueeActive) {
                        marqueeActive = true
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .then(if (marqueeActive) Modifier.basicMarquee() else Modifier)
            )
        }
    }
}

@Composable
fun RowScope.CompactOptionTile(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val view = LocalView.current
    var isWeightExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(interactionSource) {
        var pressStartTime = 0L

        interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    pressStartTime = SystemClock.elapsedRealtime()
                    view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                    isWeightExpanded = true
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    val remainingFloorDelay = 150L - (SystemClock.elapsedRealtime() - pressStartTime)
                    if (remainingFloorDelay > 0) {
                        delay(remainingFloorDelay.milliseconds)
                    }
                    isWeightExpanded = false
                    view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
                }
            }
        }
    }

    val isEffectivelySelected = (isSelected || isWeightExpanded) && enabled
    val backgroundColor by animateColorAsState(
        when {
            !enabled -> MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.5f)
            isEffectivelySelected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceBright
        },
        label = "compactOptionTileBackground"
    )
    val contentColor by animateColorAsState(
        when {
            !enabled -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
            isEffectivelySelected -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "compactOptionTileContent"
    )

    val animatedRadius by animateDpAsState(
        targetValue = if (isEffectivelySelected) 32.dp else 20.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "compactOptionTileCornerRadius"
    )
    val isHovered by interactionSource.collectIsHoveredAsState()
    val tileShadowTarget = if (isHovered && enabled) 8.dp else 0.dp
    val animatedTileShadow by animateDpAsState(
        targetValue = tileShadowTarget,
        animationSpec = tween(300),
        label = "compactOptionTileShadow"
    )

    val animatedWeight by animateFloatAsState(
        targetValue = if ((isWeightExpanded || isHovered) && enabled) 1.2f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "compactOptionTileWeight"
    )

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(animatedRadius),
        color = backgroundColor,
        contentColor = contentColor,
        shadowElevation = animatedTileShadow,
        modifier = modifier.weight(animatedWeight).height(84.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isEffectivelySelected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

@Composable
fun ScreenTitle(
    text: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null
) {
    val configuration = LocalConfiguration.current
    val isRestrictedLocale = remember(configuration) {
        val currentLocale = configuration.locales.get(0).language
        listOf("hi", "ar", "ja", "ru", "zh").contains(currentLocale)
    }

    Column(
        modifier = modifier
            .padding(bottom = 8.dp)
            .then(
                if (onLongPress != null || onClick != null) {
                    Modifier.combinedClickable(
                        onClick = onClick ?: {},
                        onLongClick = onLongPress
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.displayLarge,
            color = MaterialTheme.colorScheme.onBackground,
            letterSpacing = if (isRestrictedLocale) 0.sp else (-1).sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    topPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPureBlack = MaterialTheme.colorScheme.background == Color.Black

    val targetElevation = if (isPureBlack) 0.dp else if (isHovered) 18.dp else 4.dp
    val animatedElevation by animateDpAsState(
        targetValue = targetElevation,
        animationSpec = tween(300),
        label = "expressiveCardElevation"
    )

    Card(
        modifier = modifier
            .hoverable(interactionSource)
            .padding(vertical = 0.dp),
        shape = shape,
        elevation = CardDefaults.cardElevation(
            defaultElevation = animatedElevation,
            pressedElevation = animatedElevation,
            focusedElevation = animatedElevation,
            hoveredElevation = animatedElevation,
            draggedElevation = animatedElevation,
            disabledElevation = 0.dp
        ),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier
                .padding(start = 16.dp, top = topPadding, end = 16.dp, bottom = 16.dp)
        ) {
            content()
        }
    }
}

@Composable
fun FuckingSwitchCard(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    iconBitmap: ImageBitmap? = null,
    iconContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    hasIconContainer: Boolean = true,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val view = LocalView.current
    var isCardPressed by remember { mutableStateOf(false) }

    val isPureBlack = MaterialTheme.colorScheme.background == Color.Black
    val targetElevation = if (isPureBlack) 0.dp else if (isHovered) 18.dp else 4.dp
    val animatedElevation by animateDpAsState(
        targetValue = targetElevation,
        animationSpec = tween(300),
        label = "fuckingSwitchCardElevation"
    )

    val iconSurfaceElevation by animateDpAsState(
        targetValue = if (isHovered && enabled) 8.dp else 0.dp,
        animationSpec = tween(300),
        label = "fuckingSwitchCardIconSurfaceElevation"
    )

    val animatedAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = tween(300),
        label = "fuckingSwitchCardAlpha"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = animatedAlpha }
            .hoverable(interactionSource)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isCardPressed = true
                    waitForUpOrCancellation()
                    isCardPressed = false
                }
            }
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    onCheckedChange(!checked)
                }
            ),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = animatedElevation,
            pressedElevation = animatedElevation,
            focusedElevation = animatedElevation,
            hoveredElevation = animatedElevation,
            draggedElevation = animatedElevation,
            disabledElevation = 0.dp
        ),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (icon != null || iconPainter != null || iconBitmap != null || iconContent != null) {
                    val iconContentComposable: @Composable () -> Unit = {
                        when {
                            iconContent != null -> iconContent()
                            iconBitmap != null -> Image(
                                bitmap = iconBitmap,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            iconPainter != null -> Image(
                                painter = iconPainter,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                            icon != null -> Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    if (hasIconContainer) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shadowElevation = iconSurfaceElevation,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                iconContentComposable()
                            }
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(40.dp)
                        ) {
                            iconContentComposable()
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                ExpressiveSwitch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    enabled = enabled,
                    externalIsPressed = isCardPressed
                )
            }

            AnimatedVisibility(
                visible = content != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                if (content != null) {
                    Column(
                        modifier = Modifier
                            .clipToBounds()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 20.dp)
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
fun FuckingHeaderSwitch(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconPainter: Painter? = null,
    iconBitmap: ImageBitmap? = null,
    iconContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    content: (@Composable ColumnScope.() -> Unit)? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val view = LocalView.current
    var isCardPressed by remember { mutableStateOf(false) }

    val isPureBlack = MaterialTheme.colorScheme.background == Color.Black
    val targetElevation = if (isPureBlack) 0.dp else if (isHovered) 18.dp else 4.dp
    val animatedElevation by animateDpAsState(
        targetValue = targetElevation,
        animationSpec = tween(300),
        label = "fuckingHeaderSwitchElevation"
    )

    val iconSurfaceElevation by animateDpAsState(
        targetValue = if (isHovered && enabled) 8.dp else 0.dp,
        animationSpec = tween(300),
        label = "fuckingHeaderSwitchIconSurfaceElevation"
    )

    val animatedAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = tween(300),
        label = "fuckingHeaderSwitchAlpha"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = animatedAlpha }
            .hoverable(interactionSource)
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isCardPressed = true
                    waitForUpOrCancellation()
                    isCardPressed = false
                }
            }
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.foundation.LocalIndication.current,
                enabled = enabled,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                    onCheckedChange(!checked)
                }
            ),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = animatedElevation,
            pressedElevation = animatedElevation,
            focusedElevation = animatedElevation,
            hoveredElevation = animatedElevation,
            draggedElevation = animatedElevation,
            disabledElevation = 0.dp
        ),
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp)
                    .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (icon != null || iconPainter != null || iconBitmap != null || iconContent != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = contentColor.copy(alpha = 0.12f),
                        contentColor = contentColor,
                        shadowElevation = iconSurfaceElevation,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            when {
                                iconContent != null -> iconContent()
                                iconBitmap != null -> Image(
                                    bitmap = iconBitmap,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                                iconPainter != null -> Image(
                                    painter = iconPainter,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                                icon != null -> Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = contentColor.copy(alpha = 0.8f)
                        )
                    }
                }

                ExpressiveSwitch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    enabled = enabled,
                    externalIsPressed = isCardPressed
                )
            }

            if (content != null) {
                content()
            }
        }
    }
}

@Composable
fun LinkCard(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    painter: Painter? = null,
    subtitle: String? = null,
    isGlowing: Boolean = false,
    glowColor: Color = Color(0xFF9146FF),
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    showIndicator: Boolean = trailingContent == null,
    onLongClick: (() -> Unit)? = null,
    uiAmplitude: Float = 1.0f,
    containerColor: Color? = null,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val isPressed by interactionSource.collectIsPressedAsState()

    val infiniteTransition = rememberInfiniteTransition(label = "glow")
    val glowIntensity by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = LinearOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowIntensity"
    )

    val cardBg = containerColor ?: MaterialTheme.colorScheme.surfaceContainerHighest
    val surfaceColor = when {
        isGlowing && isPressed -> lerp(cardBg, glowColor, 0.4f)
        isGlowing -> lerp(cardBg, glowColor, 0.15f)
        isPressed -> cardBg
        else -> cardBg
    }

    val iconContainerColor = if (isGlowing) glowColor.copy(alpha = 0.25f) else MaterialTheme.colorScheme.primaryContainer
    val iconContentColor = if (isGlowing) glowColor else MaterialTheme.colorScheme.onPrimaryContainer
    val titleColor = if (isGlowing) glowColor else MaterialTheme.colorScheme.onSurface

    val isPureBlack = MaterialTheme.colorScheme.background == Color.Black
    val targetElevation = if (isPureBlack) 0.dp else if (isHovered) 18.dp else 4.dp
    val animatedElevation by animateDpAsState(
        targetValue = targetElevation,
        animationSpec = tween(300),
        label = "linkCardElevation"
    )

    Surface(
        shadowElevation = animatedElevation,
        tonalElevation = 0.dp,
        modifier = modifier
            .hoverable(interactionSource)
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .then(
                if (isGlowing) {
                    Modifier
                        .drawBehind {
                            val ampScale = if (uiAmplitude > 0f) uiAmplitude else 1.0f
                            val baseBlur = (12.dp + 8.dp * glowIntensity).toPx() * ampScale
                            
                            drawIntoCanvas { canvas ->
                                val paint = android.graphics.Paint().apply {
                                    color = glowColor.toArgb()
                                    alpha = ((0.15f + 0.15f * glowIntensity) * (ampScale.coerceAtMost(1.5f)) * 255).toInt()
                                    isAntiAlias = true
                                    maskFilter = android.graphics.BlurMaskFilter(
                                        baseBlur,
                                        android.graphics.BlurMaskFilter.Blur.NORMAL
                                    )
                                }
                                
                                val rect = androidx.compose.ui.geometry.Rect(
                                    -baseBlur / 2f,
                                    -baseBlur / 2f,
                                    size.width + baseBlur / 2f,
                                    size.height + baseBlur / 2f
                                )
                                val cornerSize = 24.dp.toPx() + baseBlur / 2f
                                canvas.nativeCanvas.drawRoundRect(
                                    rect.left,
                                    rect.top,
                                    rect.right,
                                    rect.bottom,
                                    cornerSize,
                                    cornerSize,
                                    paint
                                )
                            }

                            drawRoundRect(
                                color = glowColor.copy(alpha = (0.4f + 0.3f * glowIntensity) * (ampScale.coerceAtMost(1.5f))),
                                size = size,
                                topLeft = Offset.Zero,
                                cornerRadius = CornerRadius(24.dp.toPx()),
                                style = Stroke(width = 2.dp.toPx() * ampScale)
                            )
                        }
                } else Modifier
            ),
        shape = RoundedCornerShape(24.dp),
        color = surfaceColor,
        border = if (isGlowing) BorderStroke(2.dp, glowColor.copy(alpha = 0.5f + 0.3f * glowIntensity)) else null
    ) {

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.TEXT_HANDLE_MOVE)
                        onClick()
                    },
                    onLongClick = onLongClick?.let {
                        {
                            view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            it()
                        }
                    }
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = 20.dp,
                        end = if (showIndicator) 84.dp else 20.dp,
                        top = 16.dp,
                        bottom = 16.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = iconContainerColor,
                    contentColor = iconContentColor,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        } else if (painter != null) {
                            Icon(
                                painter = painter,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isGlowing) glowColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (trailingContent != null) {
                    trailingContent()
                }
            }

            if (showIndicator) {
                IndicatorPill(
                    isExpanded = false,
                    isLink = true,
                    onClick = onClick,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 20.dp)
                )
            }
        }
    }
}

@Composable
fun LinkCard(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isGlowing: Boolean = false,
    glowColor: Color = Color(0xFF9146FF),
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    showIndicator: Boolean = trailingContent == null,
    onLongClick: (() -> Unit)? = null,
    uiAmplitude: Float = 1.0f,
    containerColor: Color? = null,
) = LinkCard(
    title = title,
    onClick = onClick,
    modifier = modifier,
    icon = icon,
    painter = null,
    subtitle = subtitle,
    isGlowing = isGlowing,
    glowColor = glowColor,
    trailingContent = trailingContent,
    showIndicator = showIndicator,
    onLongClick = onLongClick,
    uiAmplitude = uiAmplitude,
    containerColor = containerColor
)

@Composable
fun LinkCard(
    title: String,
    painter: Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isGlowing: Boolean = false,
    glowColor: Color = Color(0xFF9146FF),
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    showIndicator: Boolean = trailingContent == null,
    onLongClick: (() -> Unit)? = null,
    uiAmplitude: Float = 1.0f,
    containerColor: Color? = null,
) = LinkCard(
    title = title,
    onClick = onClick,
    modifier = modifier,
    icon = null,
    painter = painter,
    subtitle = subtitle,
    isGlowing = isGlowing,
    glowColor = glowColor,
    trailingContent = trailingContent,
    showIndicator = showIndicator,
    onLongClick = onLongClick,
    uiAmplitude = uiAmplitude,
    containerColor = containerColor
)

@Composable
fun ExpandableExpressiveCard(
    title: String,
    icon: ImageVector,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    var cardHeight by remember { mutableStateOf(0) }
    var cardWidth by remember { mutableStateOf(0) }
    var layoutCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    LaunchedEffect(expanded) {
        if (expanded) {
            delay(350.milliseconds)
            try {
                val rootCoords = layoutCoordinates?.findRootCoordinates()
                val rootHeight = rootCoords?.size?.height?.toFloat() ?: with(density) { configuration.screenHeightDp.dp.toPx() }
                val bounds = layoutCoordinates?.boundsInRoot()

                if (bounds != null && rootHeight > 0f && cardHeight > 0) {
                    val cardTop = bounds.top
                    val cardBottom = cardTop + cardHeight
                    val isOffScreen = cardTop < 0f || cardBottom > rootHeight

                    if (isOffScreen) {
                        bringIntoViewRequester.bringIntoView()
                    }
                } else {
                    bringIntoViewRequester.bringIntoView()
                }
            } catch (e: Exception) {
                try {
                    bringIntoViewRequester.bringIntoView()
                } catch (ignored: Exception) {}
            }
        }
    }

    val dpBouncySpec: FiniteAnimationSpec<Dp> = spring(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow
    )

    val intSizeBouncySpec: FiniteAnimationSpec<IntSize> = spring(
        dampingRatio = 0.75f,
        stiffness = Spring.StiffnessMediumLow
    )

    val intSizeBouncySpecEND: FiniteAnimationSpec<IntSize> = tween(
        durationMillis = 550,
        easing = CubicBezierEasing(0.4f, 0.0f, 0.2f, 1f)
    )

    // Smoothly animate top and end padding between 20.dp (centered for 72.dp height) and 16.dp
    val pillTopPadding by animateDpAsState(
        targetValue = if (expanded) 16.dp else 20.dp,
        animationSpec = dpBouncySpec,
        label = "pillTopPadding"
    )

    val pillEndPadding by animateDpAsState(
        targetValue = if (expanded) 16.dp else 20.dp,
        animationSpec = dpBouncySpec,
        label = "pillEndPadding"
    )

    val isPureBlack = MaterialTheme.colorScheme.background == Color.Black
    val targetElevation = if (isPureBlack) 0.dp else if (isHovered) 18.dp else 4.dp
    val animatedElevation by animateDpAsState(
        targetValue = targetElevation,
        animationSpec = tween(300),
        label = "expandableCardElevation"
    )

    val cardBg = MaterialTheme.colorScheme.surfaceContainerHighest
    Card(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coordinates ->
                cardHeight = coordinates.size.height
                cardWidth = coordinates.size.width
                layoutCoordinates = coordinates
            }
            .bringIntoViewRequester(bringIntoViewRequester)
            .hoverable(interactionSource),
        shape = RoundedCornerShape(24.dp),
        elevation = CardDefaults.cardElevation(
            defaultElevation = animatedElevation,
            pressedElevation = animatedElevation,
            focusedElevation = animatedElevation,
            hoveredElevation = animatedElevation,
            draggedElevation = animatedElevation,
            disabledElevation = 0.dp
        ),
        colors = CardDefaults.cardColors(
            containerColor = cardBg
        )
    ) {
        Column() {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .clickable(
                            interactionSource = interactionSource,
                            indication = null
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
                            onExpandedChange(!expanded)
                        }
                        .padding(start = 20.dp, end = 96.dp, top = 16.dp, bottom = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    val iconSurfaceElevation by animateDpAsState(
                        targetValue = if (isHovered) 8.dp else 0.dp,
                        animationSpec = tween(300),
                        label = "cardIconSurfaceElevation"
                    )

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shadowElevation = iconSurfaceElevation,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (trailingContent != null) {
                        trailingContent()
                    }
                }

                IndicatorPill(
                    isExpanded = expanded,
                    onClick = {
                        onExpandedChange(!expanded)
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd) // Anchor strictly to TopEnd for transition to work
                        .padding(
                            top = pillTopPadding, // Animates smoothly with dpBouncySpec
                            end = pillEndPadding
                        )
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = intSizeBouncySpec,
                    expandFrom = Alignment.Bottom
                ),
                exit = shrinkVertically(
                    animationSpec = intSizeBouncySpecEND,
                    shrinkTowards = Alignment.Bottom
                )
            ) {
                Column(
                    modifier = Modifier
                        .clipToBounds()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 20.dp)
                ) {
                    content()
                }
            }
        }
    }
}



@Composable
fun IndicatorPill(
    isExpanded: Boolean,
    modifier: Modifier = Modifier,
    isLink: Boolean = false,
    onClick: (() -> Unit)? = null,
    icon: ImageVector? = null,
    contentDescription: String? = null,
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val pillShadowTarget = if (isHovered && onClick != null) 8.dp else 0.dp
    val animatedPillShadow by animateDpAsState(
        targetValue = pillShadowTarget,
        animationSpec = tween(300),
        label = "indicatorPillShadow"
    )

    // Raw instant touch state to bypass clickable's scroll-detection delay
    var isActuallyPressed by remember { mutableStateOf(false) }

    // States for minimum duration logic (100ms)
    var isVisuallyPressed by remember { mutableStateOf(false) }
    var pressStartTime by remember { mutableLongStateOf(0L) }

    // Haptics & Minimum Press Duration Handler
    LaunchedEffect(isActuallyPressed) {
        if (isActuallyPressed) {
            // Press Down: Light haptic tick immediately
            pressStartTime = System.currentTimeMillis()
            isVisuallyPressed = true
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
        } else if (pressStartTime > 0L) {
            // Release: Stronger haptic click (only if it was pressed)
            view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)

            // Ensure the visual press state lasts at least 100ms
            val elapsed = System.currentTimeMillis() - pressStartTime
            if (elapsed < 200L) {
                delay(200L - elapsed)
            }
            isVisuallyPressed = false
        }
    }

    val bouncySpec = spring<Dp>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessLow
    )

    val baseWidth = when {
        isExpanded -> 48.dp
        isLink -> 48.dp
        else -> 66.dp
    }

    val targetWidth = if (isVisuallyPressed) baseWidth - 10.dp else baseWidth

    val width by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = bouncySpec,
        label = "pillWidth"
    )
    val height by animateDpAsState(
        targetValue = if (isExpanded) 48.dp else 32.dp,
        animationSpec = bouncySpec,
        label = "pillHeight"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isExpanded) 14.dp else 16.dp,
        animationSpec = bouncySpec,
        label = "pillRadius"
    )

    val arrowRotation by animateFloatAsState(
        targetValue = if (isExpanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "pillArrowRotation"
    )

    Surface(
        onClick = {
            onClick?.invoke()
        },
        enabled = onClick != null,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = animatedPillShadow,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
            .size(width = width, height = height)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isActuallyPressed = true
                    waitForUpOrCancellation()
                    isActuallyPressed = false
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon ?: if (isLink) Icons.Default.ChevronRight else Icons.Default.ExpandMore,
                contentDescription = contentDescription,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        rotationZ = if (isLink) 0f else arrowRotation
                    }
            )
        }
    }
}

@Composable
fun ShowMoreSlidersSubCard(
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.show_more_sliders),
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val verticalPadding by animateDpAsState(
        targetValue = if (isExpanded) 12.dp else 4.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "showMoreVerticalPadding"
    )
    val spacedBy by animateDpAsState(
        targetValue = if (isExpanded) 12.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "showMoreSpacedBy"
    )
    val pillEndOffset by animateDpAsState(
        targetValue = if (isExpanded) 0.dp else 8.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "showMorePillEndOffset"
    )

    CompositionLocalProvider(
        LocalSliderInactiveTrackColor provides MaterialTheme.colorScheme.surfaceContainerHighest
    ) {
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            modifier = modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 4.dp,
                    shape = MaterialTheme.shapes.large,
                    spotColor = MaterialTheme.colorScheme.primary,
                    ambientColor = MaterialTheme.colorScheme.primary
                )
        ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = verticalPadding),
            verticalArrangement = Arrangement.spacedBy(spacedBy)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { onToggle() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Box(modifier = Modifier.offset(x = pillEndOffset)) {
                    if (trailingContent != null) {
                        trailingContent(this@Row)
                    } else {
                        IndicatorPill(
                            isExpanded = isExpanded,
                            onClick = onToggle
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 4.dp)
                ) {
                    content()
                }
            }
        }
    }
}
}

@Composable
fun CompactSliderHeader(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
fun CardHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (RowScope.() -> Unit)? = null,
    centerTitle: Boolean = false
) {
    if (centerTitle) {
        Box(
            modifier = modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(7.dp),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
            if (trailingContent != null) {
                Row(
                    modifier = Modifier.align(Alignment.CenterEnd),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    trailingContent()
                }
            }
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                modifier = Modifier.padding(7.dp).weight(1f),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (trailingContent != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    trailingContent()
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(2.dp))
}

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(vertical = 8.dp),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
fun BodyText(
    text: String,
    modifier: Modifier = Modifier,
    size: TextUnit = 16.sp,
    lineHeight: TextUnit = 24.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    color: Color = MaterialTheme.colorScheme.onBackground
) {
    Text(
        text = text,
        style = remember(size, lineHeight, fontWeight) {
            TextStyle(
                fontSize = size,
                lineHeight = lineHeight,
                fontWeight = fontWeight,
            )
        },
        color = color,
        modifier = modifier,
    )
}

@Composable
fun StartStopButton(
    running: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed         by interactionSource.collectIsPressedAsState()
    val view              = LocalView.current
    val uiAmp             = LocalUIAmplitude.current

    val scale by animateFloatAsState(
        targetValue   = if (isPressed) 0.92f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness    = Spring.StiffnessLow
        ),
        label = "buttonScale"
    )

    val containerColor by animateColorAsState(
        targetValue   = if (running) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
        animationSpec = tween(600, easing = EaseInOutCubic),
        label         = "containerColor"
    )

    val contentColor by animateColorAsState(
        targetValue   = if (running) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onSecondary,
        animationSpec = tween(600, easing = EaseInOutCubic),
        label         = "contentColor"
    )

    val isHovered by interactionSource.collectIsHoveredAsState()
    val fabElevationTarget = if (isHovered) 25.dp else 8.dp
    val animatedFabElevation by animateDpAsState(
        targetValue = fabElevationTarget,
        animationSpec = tween(300),
        label = "fabElevation"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .padding(0.dp),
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
                AnimatedContent(
                    targetState = running,
                    transitionSpec = {
                        (scaleIn() + fadeIn()).togetherWith(scaleOut() + fadeOut())
                    },
                    label = "iconTransition"
                ) { isRunning ->
                    Icon(
                        imageVector = if (isRunning) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(Modifier.width(20.dp))

                Text(
                    text = stringResource(
                        if (running) R.string.stop_visualizer
                        else R.string.start_visualizer
                    ).uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                )
            }
        }
    }
}

@Composable
fun VisualizerStartEffect(
    animationKey: Int,
    fabCenter: Offset?,
    overlayOrigin: Offset,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(0f) }
    val color = MaterialTheme.colorScheme.primary

    LaunchedEffect(animationKey) {
        if (animationKey == 0 || fabCenter == null) return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1200, easing = EaseOutCubic),
        )
    }

    Canvas(modifier = modifier.fillMaxSize().blur(24.dp)) {
        val animationProgress = progress.value
        val centerInRoot = fabCenter ?: return@Canvas
        if (animationProgress <= 0f || animationProgress >= 1f) return@Canvas

        val center = centerInRoot - overlayOrigin
        val farthestX = maxOf(center.x, size.width - center.x)
        val farthestY = maxOf(center.y, size.height - center.y)
        val radius = sqrt(farthestX * farthestX + farthestY * farthestY) * animationProgress
        val opacity = 1f - animationProgress

        drawCircle(
            color = color.copy(alpha = 0.4f * opacity),
            radius = radius,
            center = center,
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = 0.58f * opacity),
                    color.copy(alpha = 0.32f * opacity),
                    Color.Transparent,
                ),
                center = center,
                radius = radius.coerceAtLeast(1f),
            ),
            size = size,
        )
        drawCircle(
            color = color.copy(alpha = 0.55f * opacity),
            radius = radius,
            center = center,
            style = Stroke(width = 48.dp.toPx()),
        )
    }
}

@Composable
fun ExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    externalIsPressed: Boolean? = null,
) {
    val view = LocalView.current
    val uiAmp = LocalUIAmplitude.current // E.g., 1.0f base

    val interactionSource = remember { MutableInteractionSource() }

    // Raw instant touch state to bypass the scroll-detection delay of clickable
    var isActuallyPressed by remember { mutableStateOf(false) }

    // States for minimum duration logic
    var isVisuallyPressed by remember { mutableStateOf(false) }
    var pressStartTime by remember { mutableLongStateOf(0L) }

    val shouldBePressed = isActuallyPressed || (externalIsPressed == true)

    // 1. Base Dimensions
    val trackHeight = 32.dp
    val baseTrackWidth = 52.dp
    val thumbSize = 24.dp
    val thumbPadding = 4.dp

    // Calculate actual physical width dynamically based on uiAmp
    val dynamicTrackWidth = baseTrackWidth * (1 + ((uiAmp - 1) / 2))

    // 2. Minimum Press Duration & Haptics
    LaunchedEffect(shouldBePressed) {
        if (shouldBePressed) {
            // User pressed down
            pressStartTime = System.currentTimeMillis()
            isVisuallyPressed = true
            if (isActuallyPressed) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        } else {
            // User released. Check how long it's been.
            val elapsed = System.currentTimeMillis() - pressStartTime
            if (elapsed < 100L) {
                // Wait out the remainder of the 100ms before releasing the visual state
                delay(100L - elapsed)
            }
            isVisuallyPressed = false
        }
    }

    // 3. Squash and Stretch (Jelly Physics for the whole pill on press)
    val pressScaleX by animateFloatAsState(
        targetValue = if (isVisuallyPressed) 1.05f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "pressScaleX"
    )
    val pressScaleY by animateFloatAsState(
        targetValue = if (isVisuallyPressed) 0.85f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "pressScaleY"
    )

    // 4. Color Animations
    val cardBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val trackColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else cardBg,
        label = "trackColor"
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
        label = "thumbColor"
    )
    val iconColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "iconColor"
    )
    val outlineColor by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primary else thumbColor,
        label = "outlineColor"
    )
    val closeIconColor by animateColorAsState(
        targetValue = if (checked) iconColor else MaterialTheme.colorScheme.surface,
        label = "closeIconColor"
    )

    // 5. Thumb Position & Icon Animation
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) (dynamicTrackWidth - thumbSize - (thumbPadding * 2)) else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "thumbOffset"
    )
    val iconRotation by animateFloatAsState(
        targetValue = if (checked) 0f else -180f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "iconRotation"
    )
    val iconAlphaCheck by animateFloatAsState(targetValue = if (checked) 1f else 0f, label = "alphaCheck")
    val iconAlphaClose by animateFloatAsState(targetValue = if (checked) 0f else 1f, label = "alphaClose")

    val isHovered by interactionSource.collectIsHoveredAsState()
    val switchShadowTarget = if (isHovered && enabled) 8.dp else 0.dp
    val animatedSwitchShadow by animateDpAsState(
        targetValue = switchShadowTarget,
        animationSpec = tween(300),
        label = "switchShadow"
    )

    // 6. The Layout
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressScaleX
                scaleY = pressScaleY
                transformOrigin = TransformOrigin.Center
            }
            .width(dynamicTrackWidth) // ACTUAL width changes here based on uiAmp
            .height(trackHeight)
            .shadow(elevation = animatedSwitchShadow, shape = CircleShape)
            .clip(CircleShape)
            .background(trackColor)
            .border(width = 2.dp, color = outlineColor, shape = CircleShape)
            .hoverable(interactionSource)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isActuallyPressed = true
                    waitForUpOrCancellation()
                    isActuallyPressed = false
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null, // Disable default ripple so custom scale shines
                enabled = enabled
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                onCheckedChange?.invoke(!checked)
            }
            .padding(thumbPadding),
        contentAlignment = Alignment.CenterStart
    ) {
        val animatedThumbSize by animateDpAsState(
            targetValue = if (isHovered && enabled) thumbSize + 2.dp else thumbSize,
            animationSpec = tween(300),
            label = "switchThumbSize"
        )
        val animatedThumbShadow by animateDpAsState(
            targetValue = if (isHovered && enabled) 8.dp else 0.dp,
            animationSpec = tween(300),
            label = "switchThumbShadow"
        )

        // The Thumb
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(animatedThumbSize)
                .shadow(elevation = animatedThumbShadow, shape = CircleShape)
                .clip(CircleShape)
                .background(thumbColor),
            contentAlignment = Alignment.Center
        ) {
            // Container for spinning the icons
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer { rotationZ = iconRotation },
                contentAlignment = Alignment.Center
            ) {
                // Check Icon
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = iconColor,
                    modifier = Modifier.graphicsLayer { alpha = iconAlphaCheck }
                )
                // Close Icon
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = null,
                    tint = closeIconColor,
                    modifier = Modifier.graphicsLayer { alpha = iconAlphaClose }
                )
            }
        }
    }
}

@Composable
fun NativeBottomBar(
    selectedTab: Tab,
    visibleTabs: List<Tab>,
    onTabSelected: (Tab) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    // Pull the shadow up above the bar so it casts over the screen content
                    translationY = -7.dp.toPx()
                }
                .height(7.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.2f)
                        )
                    )
                )
        ){}
        CompositionLocalProvider(
            LocalRippleConfiguration provides null
        ) {
            NavigationBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 10.dp),
                containerColor = Color.Transparent,
                windowInsets = WindowInsets(0, 0, 0, 0)
            ) {
                    val uiAmp = LocalUIAmplitude.current

                    // Iterate over all possible tabs so hiding/showing tabs can animate smoothly
                    Tab.entries.forEach { tab ->
                        val isVisible = tab in visibleTabs
                        val isSelected = tab == selectedTab

                        // 1. Animate the weight: moderate bounce on entry, 400ms EaseOutCubic on exit
                        val animatedWeight by animateFloatAsState(
                            targetValue = if (isVisible) 1f else 0.00000001f,
                            animationSpec = if (isVisible) {
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            } else {
                                tween(
                                    durationMillis = 400,
                                    easing = EaseOutCubic
                                )
                            },
                            label = "nav_tab_weight"
                        )

                        // 2. Animate scale/alpha so the tab cleanly fades & shrinks as weight decreases
                        val animatedAlpha by animateFloatAsState(
                            targetValue = if (isVisible) 1f else 0f,
                            animationSpec = tween(durationMillis = 150),
                            label = "nav_tab_alpha"
                        )

                        val animatedOffsetY by animateDpAsState(
                            targetValue = if (isVisible) 0.dp else 24.dp,
                            animationSpec = if (isVisible) {
                                spring(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            } else {
                                tween(
                                    durationMillis = 400,
                                    easing = EaseOutCubic
                                )
                            },
                            label = "nav_tab_offset"
                        )

                        val selectionScale by animateFloatAsState(
                            targetValue = if (isSelected) 1.12f else 0.95f,
                            animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMedium),
                            label = "nav_selection_scale"
                        )

                        val selectionFactor by animateFloatAsState(
                            targetValue = if (isSelected) 1.0f else 0.0f,
                            animationSpec = spring(Spring.DampingRatioLowBouncy, Spring.StiffnessLow),
                            label = "nav_selection_factor"
                        )

                        // Render tab only if it has a noticeable weight
                        if (animatedWeight > 0.0000005f) {
                            NavigationBarItem(
                                modifier = Modifier
                                    .weight(animatedWeight)
                                    .graphicsLayer {
                                        alpha = animatedAlpha
                                        translationY = animatedOffsetY.toPx()
                                    },
                                selected = isSelected,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    if (!isSelected && isVisible) {
                                        onTabSelected(tab)
                                    }
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                icon = {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        val basePillWidth = 64.dp
                                        val pillWidth =
                                            basePillWidth * (1.0f + (uiAmp - 1.0f) * selectionFactor)

                                        Box(
                                            modifier = Modifier
                                                .width(pillWidth * selectionFactor)
                                                .height(32.dp)
                                                .graphicsLayer { alpha = selectionFactor }
                                                .background(
                                                    color = MaterialTheme.colorScheme.primaryContainer,
                                                    shape = CircleShape
                                                )
                                        )

                                        val iconModifier = Modifier
                                            .size(24.dp)
                                            .graphicsLayer {
                                                scaleX = selectionScale
                                                scaleY = selectionScale
                                            }

                                        when (tab) {
                                            Tab.Audio -> Icon(
                                                painter = painterResource(R.drawable.ic_notif_monochrome),
                                                contentDescription = stringResource(tab.labelRes),
                                                modifier = iconModifier
                                            )

                                            Tab.Glyphs -> Icon(
                                                painter = painterResource(R.drawable.ic_nav_glyphs),
                                                contentDescription = stringResource(tab.labelRes),
                                                modifier = iconModifier
                                            )

                                            Tab.Visuals -> Icon(
                                                Icons.Default.Layers,
                                                stringResource(tab.labelRes),
                                                modifier = iconModifier
                                            )

                                            Tab.Haptics -> Icon(
                                                Icons.Filled.Vibration,
                                                stringResource(tab.labelRes),
                                                modifier = iconModifier
                                            )

                                            Tab.Flashlight -> Icon(
                                                Icons.Filled.FlashlightOn,
                                                stringResource(tab.labelRes),
                                                modifier = iconModifier
                                            )

                                            Tab.Settings -> Icon(
                                                Icons.Filled.Settings,
                                                stringResource(tab.labelRes),
                                                modifier = iconModifier
                                            )
                                        }
                                    }
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = Color.Transparent,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ExpressiveSplitButton(
    items: List<T>,
    selectedItem: T,
    onItemSelection: (T) -> Unit,
    labelProvider: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    maxButtonsPerRow: Int? = null,
    showPreview: Boolean = false,
    previewContent: @Composable ((T) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val uiAmp = LocalUIAmplitude.current
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.labelMedium

    // 1. Resolve Composable labels into plain strings safely in the Composable pipeline
    val resolvedLabels = items.associateWith { labelProvider(it) }

    // 2. Wrap in BoxWithConstraints to get available width for overflow detection
    BoxWithConstraints(modifier = modifier) {
        val maxWidth = maxWidth

        // 3. Chunk items into rows using actual text measurement
        val chunkedRows = remember(items, resolvedLabels, maxButtonsPerRow, maxWidth, style, density) {
            if (maxButtonsPerRow != null) {
                if (items.size == 4 && maxButtonsPerRow == 3) {
                    items.chunked(2)
                } else {
                    items.chunked(maxButtonsPerRow)
                }
            } else {
                val rows = mutableListOf<List<T>>()
                var currentRow = mutableListOf<T>()

                items.forEach { item ->
                    val nextRow = currentRow + item
                    val n = nextRow.size

                    // Calculation: (TotalWidth - RowSpacings) / N - ButtonPadding
                    // Each button has Row arrangement spacedBy(4.dp) and internal padding(horizontal=4.dp)
                    val availableWidthPerButton = if (maxWidth < Dp.Infinity) {
                        (maxWidth - (n - 1).dp * 4) / n - 8.dp
                    } else {
                        Dp.Infinity
                    }

                    val availableWidthPx = with(density) {
                        if (availableWidthPerButton < Dp.Infinity) availableWidthPerButton.toPx() else Float.MAX_VALUE
                    }

                    var allFit = true
                    for (rowItem in nextRow) {
                        val labelText = resolvedLabels[rowItem].orEmpty()
                        val textWidth = textMeasurer.measure(
                            text = labelText,
                            style = style,
                            maxLines = 1
                        ).size.width

                        if (textWidth > availableWidthPx) {
                            allFit = false
                            break
                        }
                    }

                    if (allFit || currentRow.isEmpty()) {
                        currentRow.add(item)
                    } else {
                        rows.add(currentRow)
                        currentRow = mutableListOf(item)
                    }
                }
                if (currentRow.isNotEmpty()) {
                    rows.add(currentRow)
                }
                rows
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            chunkedRows.forEachIndexed { rowIndex, rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    rowItems.forEachIndexed { itemIndex, item ->
                        val isSelected = item == selectedItem
                        var isPressed by remember { mutableStateOf(false) }

                        val bouncySpec = spring<Float>(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                        val dpBouncySpec = spring<androidx.compose.ui.unit.Dp>(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessLow
                        )

                        val selectionFactor by animateFloatAsState(
                            targetValue = if (isSelected) 1.0f else 0.0f,
                            animationSpec = bouncySpec,
                            label = "SelectionFactor"
                        )

                        val baseWeight by animateFloatAsState(
                            targetValue = if (isPressed) 0.89f 
                                          else if (isSelected) 1.2f 
                                          else 1.0f,
                            animationSpec = bouncySpec,
                            label = "ExpressiveWeightAnimationBase"
                        )
                        
                        val animatedWeight = baseWeight * (1.0f + (uiAmp - 1.0f) * selectionFactor)

                        // Color transitions
                        val targetContainerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceBright
                        }

                        val targetContentColor = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        val containerColor by animateColorAsState(
                            targetValue = targetContainerColor,
                            animationSpec = tween(durationMillis = 250),
                            label = "ContainerColorAnimation"
                        )

                        val contentColor by animateColorAsState(
                            targetValue = targetContentColor,
                            animationSpec = tween(durationMillis = 250),
                            label = "ContentColorAnimation"
                        )

                        // Edge rounding physics logic
                        val fullyRounded = 20.dp
                        val innerRounded = 8.dp // Unified - truly sharp inner edges for the box look

                        val isFirstRow = rowIndex == 0
                        val isLastRow = rowIndex == chunkedRows.size - 1
                        val isFirstInRow = itemIndex == 0
                        val isLastInRow = itemIndex == rowItems.size - 1

                        val targetTopStart = if (isSelected || (isFirstRow && isFirstInRow)) fullyRounded else innerRounded
                        val targetTopEnd = if (isSelected || (isFirstRow && isLastInRow)) fullyRounded else innerRounded
                        val targetBottomStart = if (isSelected || (isLastRow && isFirstInRow)) fullyRounded else innerRounded
                        val targetBottomEnd = if (isSelected || (isLastRow && isLastInRow)) fullyRounded else innerRounded

                        val topStart by animateDpAsState(targetValue = targetTopStart, animationSpec = dpBouncySpec, label = "TopStart")
                        val bottomStart by animateDpAsState(targetValue = targetBottomStart, animationSpec = dpBouncySpec, label = "BottomStart")
                        val topEnd by animateDpAsState(targetValue = targetTopEnd, animationSpec = dpBouncySpec, label = "TopEnd")
                        val bottomEnd by animateDpAsState(targetValue = targetBottomEnd, animationSpec = dpBouncySpec, label = "BottomEnd")

                        val dynamicButtonShape = RoundedCornerShape(
                            topStart = topStart.coerceAtLeast(0.dp),
                            bottomStart = bottomStart.coerceAtLeast(0.dp),
                            topEnd = topEnd.coerceAtLeast(0.dp),
                            bottomEnd = bottomEnd.coerceAtLeast(0.dp)
                        )

                        val interactionSource = remember { MutableInteractionSource() }
                        val isHovered by interactionSource.collectIsHoveredAsState()
                        val itemShadowTarget = if (isHovered) 8.dp else 0.dp
                        val animatedItemShadow by animateDpAsState(
                            targetValue = itemShadowTarget,
                            animationSpec = tween(300),
                            label = "segmentedItemShadow"
                        )

                        LaunchedEffect(interactionSource) {
                            var pressStartTime = 0L
                            interactionSource.interactions.collect { interaction ->
                                when (interaction) {
                                    is PressInteraction.Press -> {
                                        pressStartTime = SystemClock.elapsedRealtime()
                                        isPressed = true
                                        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                                    }
                                    is PressInteraction.Release -> {
                                        val elapsed = SystemClock.elapsedRealtime() - pressStartTime
                                        val remainingDelay = 50L - elapsed
                                        if (remainingDelay > 0) {
                                            delay(remainingDelay)
                                        }
                                        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
                                        delay(120)
                                        isPressed = false
                                    }
                                    is PressInteraction.Cancel -> {
                                        isPressed = false
                                    }
                                }
                            }
                        }

                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
                            Surface(
                                onClick = {
                                    if (!isSelected) {
                                        onItemSelection(item)
                                    }
                                },
                                color = containerColor,
                                contentColor = contentColor,
                                shape = dynamicButtonShape,
                                shadowElevation = animatedItemShadow,
                                modifier = Modifier.weight(animatedWeight),
                                interactionSource = interactionSource
                            ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = resolvedLabels[item] ?: "",
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (previewContent != null) {
                                    AnimatedVisibility(
                                        visible = showPreview,
                                        enter = fadeIn(animationSpec = tween(300)) + expandVertically(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessLow
                                            )
                                        ),
                                        exit = fadeOut(animationSpec = tween(250)) + shrinkVertically(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    ) {
                                        Column {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            previewContent(item)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveSlider(
    modifier: Modifier = Modifier,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    animateValueChanges: Boolean = true,
    enableCornerShrinking: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val uiAmp = LocalUIAmplitude.current

    val isPressed by interactionSource.collectIsPressedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val isActive = isPressed || isDragged

    val wasActive = remember { mutableStateOf(false) }

    val view = LocalView.current
    var showDialog by remember { mutableStateOf(false) }

    // Trigger haptic on Press/Release (skip initial state)
    LaunchedEffect(isActive) {
        if (!wasActive.value && isActive) {
            // Trigger on press (transition from false to true)
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
        } else if (wasActive.value && !isActive) {
            // Trigger on release (transition from true to false)
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
        }
        wasActive.value = isActive
    }

    val animatedValue by animateFloatAsState(
        targetValue = value,
        animationSpec = if (!animateValueChanges || isDragged) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "slider_value_animation"
    )

    val isHovered by interactionSource.collectIsHoveredAsState()
    val sliderShadowTarget = if (isHovered) 8.dp else 0.dp
    val animatedSliderShadow by animateDpAsState(
        targetValue = sliderShadowTarget,
        animationSpec = tween(300),
        label = "sliderHoverShadow"
    )

    // The "Expressive" factor (1.0 to 1.8)
    val animationFactor by animateFloatAsState(
        targetValue = if (isActive) 2.1f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "expressive_bounce"
    )

    Box(
        modifier = modifier
            .hoverable(interactionSource)
            .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(pass = PointerEventPass.Initial)
                val downPos = down.position
                val touchSlop = viewConfiguration.touchSlop
                var isLongPress = false
                try {
                    withTimeout(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                break
                            }
                            if ((change.position - downPos).getDistance() > touchSlop) {
                                break
                            }
                        }
                    }
                } catch (e: PointerEventTimeoutCancellationException) {
                    isLongPress = true
                }
                if (isLongPress) {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    showDialog = true
                }
            }
        }
    ) {
        Slider(
            value = animatedValue,
            onValueChange = { newValue: Float ->
                if (newValue != value) {
                    if (!isDragged) {
                        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                    }
                    onValueChange(newValue)
                }
            },
            valueRange = valueRange,
            steps = steps,
            interactionSource = interactionSource,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .pointerInput(isActive) {
                    if (isActive) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                event.changes.forEach { if (it.pressed) it.consume() }
                            }
                        }
                    }
                }
                .pointerInteropFilter { motionEvent ->
                    if (motionEvent.action == MotionEvent.ACTION_DOWN) {
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    false
                },
            thumb = @Composable {
                val isHovered by interactionSource.collectIsHoveredAsState()
                val hoverThumbWidth = if (isHovered) 8.dp else (4.dp / animationFactor)
                val animatedThumbWidth by animateDpAsState(
                    targetValue = hoverThumbWidth,
                    animationSpec = tween(300),
                    label = "sliderThumbWidth"
                )
                val animatedThumbShadow by animateDpAsState(
                    targetValue = if (isHovered) 8.dp else 0.dp,
                    animationSpec = tween(300),
                    label = "sliderThumbShadow"
                )

                Box(
                    modifier = Modifier
                        .size(width = animatedThumbWidth, height = 44.dp * (animationFactor * 0.8f).coerceAtLeast(1f))
                        .shadow(elevation = animatedThumbShadow, shape = RoundedCornerShape(2.dp))
                        .background(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(2.dp)
                        )
                )
            },
            track = @Composable { sliderState ->
                val trackHeight = 16.dp * animationFactor * uiAmp

                val subCardInactiveTrackColor = LocalSliderInactiveTrackColor.current
                val effectiveInactiveTrackColor =
                    subCardInactiveTrackColor ?: MaterialTheme.colorScheme.surfaceBright

                val trackColors = SliderDefaults.colors(
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = effectiveInactiveTrackColor
                )

                SliderDefaults.Track(
                    sliderState = sliderState,
                    modifier = Modifier.height(trackHeight),
                    thumbTrackGapSize = 4.dp,
                    colors = trackColors
                )
            }
        )
    }

    if (showDialog) {
        SliderValueInputDialog(
            currentValue = value,
            valueRange = valueRange,
            steps = steps,
            onDismiss = { showDialog = false },
            onConfirm = { newValue ->
                onValueChange(newValue)
                showDialog = false
            }
        )
    }
}

private fun formatSliderNumber(num: Float): String {
    return if (num == num.toInt().toFloat()) {
        num.toInt().toString()
    } else {
        String.format(java.util.Locale.US, "%.2f", num).trimEnd('0').trimEnd('.')
    }
}

private fun parseSliderInput(text: String): Float? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null
    val normalized = trimmed
        .replace(',', '.')
        .let { if (it.startsWith('.')) "0$it" else it }
    return normalized.toFloatOrNull()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BnmvAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    bodyText: String? = null,
    dismissButtonText: String = stringResource(R.string.i_dont_give_a_fuck),
    confirmButtonText: String = stringResource(R.string.ok),
    onConfirm: () -> Unit = onDismissRequest,
    onDismiss: () -> Unit = onDismissRequest,
    confirmEnabled: Boolean = true,
    showDismissButton: Boolean = true,
    content: @Composable (ColumnScope.() -> Unit)? = null
) {
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        val isPureBlack = MaterialTheme.colorScheme.background == Color.Black
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = if (isPureBlack) 0.dp else 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(min = 360.dp, max = 580.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                if (bodyText != null) {
                    Text(
                        text = bodyText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (content != null) {
                    content()
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val haptics = LocalHapticFeedback.current
                    if (showDismissButton) {
                        OutlinedButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDismiss()
                            },
                            modifier = Modifier.weight(5f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = dismissButtonText,
                                maxLines = 1
                            )
                        }
                    }

                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onConfirm()
                        },
                        enabled = confirmEnabled,
                        modifier = if (showDismissButton) Modifier.weight(1f) else Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Text(confirmButtonText)
                    }
                }
            }
        }
    }
}

@Composable
private fun SliderValueInputDialog(
    currentValue: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onDismiss: () -> Unit,
    onConfirm: (Float) -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val rangeText = remember(valueRange) {
        "${formatSliderNumber(valueRange.start)} - ${formatSliderNumber(valueRange.endInclusive)}"
    }
    val formattedCurrent = remember(currentValue) {
        formatSliderNumber(currentValue)
    }

    val invalidNumMsg = stringResource(R.string.error_invalid_number)
    val rangeMinStr = remember(valueRange.start) { formatSliderNumber(valueRange.start) }
    val rangeMaxStr = remember(valueRange.endInclusive) { formatSliderNumber(valueRange.endInclusive) }
    val outOfRangeMsg = stringResource(R.string.error_value_out_of_range, rangeMinStr, rangeMaxStr)

    val validationResult = remember(inputText, valueRange, invalidNumMsg, outOfRangeMsg) {
        val trimmed = inputText.trim()
        if (trimmed.isEmpty()) {
            Triple(null, false, null)
        } else {
            val parsed = parseSliderInput(inputText)
            if (parsed == null) {
                Triple(invalidNumMsg, false, null)
            } else if (parsed !in valueRange) {
                Triple(outOfRangeMsg, false, null)
            } else {
                Triple(null, true, parsed)
            }
        }
    }

    val errorMessage = validationResult.first
    val isValid = validationResult.second
    val parsedValue = validationResult.third

    val submit: () -> Unit = remember(isValid, parsedValue, steps, valueRange, onConfirm) {
        {
            if (isValid && parsedValue != null) {
                val finalVal = if (steps > 0) {
                    val stepSize = (valueRange.endInclusive - valueRange.start) / (steps + 1)
                    val stepIndex = Math.round((parsedValue - valueRange.start) / stepSize)
                    (valueRange.start + stepIndex * stepSize).coerceIn(valueRange.start, valueRange.endInclusive)
                } else {
                    parsedValue
                }
                onConfirm(finalVal)
            }
        }
    }

    BnmvAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.set_precise_value),
        confirmButtonText = stringResource(R.string.dialog_set),
        onDismiss = onDismiss,
        onConfirm = submit,
        confirmEnabled = isValid,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.current_value_format, formattedCurrent),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = rangeText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    },
                    isError = errorMessage != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submit() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    )

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
}

@Composable
private fun RangeSliderValueInputDialog(
    currentRange: ClosedFloatingPointRange<Float>,
    valueRange: ClosedFloatingPointRange<Float>,
    onDismiss: () -> Unit,
    onConfirm: (ClosedFloatingPointRange<Float>) -> Unit
) {
    var minInputText by remember { mutableStateOf("") }
    var maxInputText by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val rangeMinStr = remember(valueRange.start) { formatSliderNumber(valueRange.start) }
    val rangeMaxStr = remember(valueRange.endInclusive) { formatSliderNumber(valueRange.endInclusive) }
    val rangePlaceholder = remember(rangeMinStr, rangeMaxStr) { "$rangeMinStr - $rangeMaxStr" }

    val formattedMinCurrent = remember(currentRange.start) { formatSliderNumber(currentRange.start) }
    val formattedMaxCurrent = remember(currentRange.endInclusive) { formatSliderNumber(currentRange.endInclusive) }

    val invalidNumMsg = stringResource(R.string.error_invalid_number)
    val outOfRangeMsg = stringResource(R.string.error_value_out_of_range, rangeMinStr, rangeMaxStr)
    val minGtMaxMsg = stringResource(R.string.error_min_greater_than_max)

    val validationResult = remember(minInputText, maxInputText, valueRange, invalidNumMsg, outOfRangeMsg, minGtMaxMsg) {
        val minTrimmed = minInputText.trim()
        val maxTrimmed = maxInputText.trim()

        val parsedMin = parseSliderInput(minInputText)
        val parsedMax = parseSliderInput(maxInputText)

        val minErr = when {
            minTrimmed.isEmpty() -> null
            parsedMin == null -> invalidNumMsg
            parsedMin !in valueRange -> outOfRangeMsg
            else -> null
        }

        val isOrderValid = parsedMin != null && parsedMax != null && parsedMin <= parsedMax

        val maxErr = when {
            maxTrimmed.isEmpty() -> null
            parsedMax == null -> invalidNumMsg
            parsedMax !in valueRange -> outOfRangeMsg
            parsedMin != null && !isOrderValid -> minGtMaxMsg
            else -> null
        }

        val isValid = parsedMin != null && parsedMax != null &&
                parsedMin in valueRange && parsedMax in valueRange && isOrderValid

        ValidationState(minErr, maxErr, isValid, parsedMin, parsedMax)
    }

    val (minErrorMessage, maxErrorMessage, isValid, parsedMin, parsedMax) = validationResult

    val submit: () -> Unit = remember(isValid, parsedMin, parsedMax, onConfirm) {
        {
            if (isValid && parsedMin != null && parsedMax != null) {
                onConfirm(parsedMin..parsedMax)
            }
        }
    }

    BnmvAlertDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.set_precise_value),
        confirmButtonText = stringResource(R.string.dialog_set),
        onDismiss = onDismiss,
        onConfirm = submit,
        confirmEnabled = isValid,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(
                        R.string.current_range_format,
                        formattedMinCurrent,
                        formattedMaxCurrent
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = minInputText,
                    onValueChange = { minInputText = it },
                    label = { Text(stringResource(R.string.label_min_value)) },
                    placeholder = {
                        Text(
                            text = rangePlaceholder,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    },
                    isError = minErrorMessage != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                )
                if (minErrorMessage != null) {
                    Text(
                        text = minErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = maxInputText,
                    onValueChange = { maxInputText = it },
                    label = { Text(stringResource(R.string.label_max_value)) },
                    placeholder = {
                        Text(
                            text = rangePlaceholder,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                        )
                    },
                    isError = maxErrorMessage != null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { submit() }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (maxErrorMessage != null) {
                    Text(
                        text = maxErrorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    )

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
}

private data class ValidationState(
    val minErr: String?,
    val maxErr: String?,
    val isValid: Boolean,
    val parsedMin: Float?,
    val parsedMax: Float?
)

@Composable
fun ExpressiveRangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    enableCornerShrinking: Boolean = true
) {
    val startInteractionSource = remember { MutableInteractionSource() }
    val endInteractionSource = remember { MutableInteractionSource() }
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val uiAmp = LocalUIAmplitude.current

    val startActive by startInteractionSource.collectIsPressedAsState()
    val startDragged by startInteractionSource.collectIsDraggedAsState()
    val isDragged by interactionSource.collectIsDraggedAsState()
    val endActive by endInteractionSource.collectIsPressedAsState()
    val endDragged by endInteractionSource.collectIsDraggedAsState()

    val view = LocalView.current
    val isAnyActive = startActive || startDragged || endActive || endDragged
    val wasActive = remember { mutableStateOf(false) }

    var showDialog by remember { mutableStateOf(false) }

    // Trigger haptic on Press/Release (skip initial state)
    LaunchedEffect(isAnyActive) {
        if (!wasActive.value && isAnyActive) {
            // Trigger on press (transition from false to true)
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
        } else if (wasActive.value && !isAnyActive) {
            // Trigger on release (transition from true to false)
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_FREQUENT_TICK)
        }
        wasActive.value = isAnyActive
    }

    // Animation and Haptic logic remains the same...
    val animationFactor by animateFloatAsState(
        targetValue = if (isAnyActive) 2.1f else 1.0f,
        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow),
        label = "track_bloom"
    )

    val startThumbFactor by animateFloatAsState(if (startActive || startDragged) 2.1f else 1.0f)
    val endThumbFactor by animateFloatAsState(if (endActive || endDragged) 2.1f else 1.0f)

    val animatedStart by animateFloatAsState(
        targetValue = value.start,
        animationSpec = if (isDragged) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "slider_start_animation"
    )

    val animatedEnd by animateFloatAsState(
        targetValue = value.endInclusive,
        animationSpec = if (isDragged) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "slider_end_animation"
    )

    val isHoveredStart by startInteractionSource.collectIsHoveredAsState()
    val isHoveredEnd by endInteractionSource.collectIsHoveredAsState()
    val isHoveredMain by interactionSource.collectIsHoveredAsState()
    val isHovered = isHoveredStart || isHoveredEnd || isHoveredMain
    val rangeSliderShadowTarget = if (isHovered) 8.dp else 0.dp
    val animatedRangeSliderShadow by animateDpAsState(
        targetValue = rangeSliderShadowTarget,
        animationSpec = tween(300),
        label = "rangeSliderHoverShadow"
    )

    Box(
        modifier = modifier
            .hoverable(interactionSource)
            .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(pass = PointerEventPass.Initial)
                val downPos = down.position
                val touchSlop = viewConfiguration.touchSlop
                var isLongPress = false
                try {
                    withTimeout(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null || !change.pressed) {
                                break
                            }
                            if ((change.position - downPos).getDistance() > touchSlop) {
                                break
                            }
                        }
                    }
                } catch (e: PointerEventTimeoutCancellationException) {
                    isLongPress = true
                }
                if (isLongPress) {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    showDialog = true
                }
            }
        }
    ) {
        RangeSlider(
            value = animatedStart..animatedEnd,
            onValueChange = { newValue: ClosedFloatingPointRange<Float> ->
                onValueChange(newValue)
            },
            valueRange = valueRange,
            startInteractionSource = startInteractionSource,
            endInteractionSource = endInteractionSource,
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .pointerInput(isAnyActive) {
                    if (isAnyActive) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                event.changes.forEach { if (it.pressed) it.consume() }
                            }
                        }
                    }
                }
                .pointerInteropFilter { motionEvent ->
                    if (motionEvent.action == MotionEvent.ACTION_DOWN) {
                        view.parent?.requestDisallowInterceptTouchEvent(true)
                    }
                    false
                },
            startThumb = @Composable { ExpressiveThumb(factor = startThumbFactor, interactionSource = startInteractionSource) },
            endThumb = @Composable { ExpressiveThumb(factor = endThumbFactor, interactionSource = endInteractionSource) },
            track = @Composable { rangeSliderState ->
                val trackHeight = 16.dp * animationFactor * uiAmp
                val subCardInactiveTrackColor = LocalSliderInactiveTrackColor.current
                val effectiveInactiveTrackColor = subCardInactiveTrackColor ?: MaterialTheme.colorScheme.surfaceBright

                val startProgress = (animatedStart - valueRange.start) / (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
                val endProgress = (animatedEnd - valueRange.start) / (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.001f)
                val minEdgeDistance = minOf(startProgress, 1f - startProgress, endProgress, 1f - endProgress)
                val cornerShrinkFactor = if (enableCornerShrinking) {
                    if (isAnyActive) 0.3f else (0.4f + minEdgeDistance * 0.6f)
                } else {
                    1.0f
                }
                val effectiveInsideCornerSize = 2.dp * cornerShrinkFactor

                SliderDefaults.Track(
                    rangeSliderState = rangeSliderState,
                    modifier = Modifier.height(trackHeight),
                    thumbTrackGapSize = 4.dp,
                    trackInsideCornerSize = effectiveInsideCornerSize,
                    drawStopIndicator = null,
                    colors = SliderDefaults.colors(
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = effectiveInactiveTrackColor
                    )
                )
            }
        )
    }

    if (showDialog) {
        RangeSliderValueInputDialog(
            currentRange = value,
            valueRange = valueRange,
            onDismiss = { showDialog = false },
            onConfirm = { newRange ->
                onValueChange(newRange)
                showDialog = false
            }
        )
    }
}

@Composable
private fun ExpressiveThumb(factor: Float, interactionSource: MutableInteractionSource) {
    val isHovered by interactionSource.collectIsHoveredAsState()
    val hoverThumbWidth = if (isHovered) 8.dp else (4.dp / factor)
    val animatedThumbWidth by animateDpAsState(
        targetValue = hoverThumbWidth,
        animationSpec = tween(300),
        label = "rangeThumbWidth"
    )
    val animatedThumbShadow by animateDpAsState(
        targetValue = if (isHovered) 8.dp else 0.dp,
        animationSpec = tween(300),
        label = "rangeThumbShadow"
    )
    val thumbHeight = 40.dp * (factor * 0.8f).coerceAtLeast(1f)

    Box(
        modifier = Modifier
            .hoverable(interactionSource)
            .size(width = animatedThumbWidth, height = thumbHeight)
            .shadow(elevation = animatedThumbShadow, shape = RoundedCornerShape(2.dp))
            .background(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(2.dp)
            )
    )
}

@Composable
fun DisabledFeaturePlaceholder(
    tab: Tab,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight() // Changed from fillMaxSize() so it doesn't fight height constraints
            .fillMaxWidth()  // Allows it to take up all the space assigned by the parent weight
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val icon = when (tab) {
            Tab.Glyphs -> painterResource(R.drawable.ic_nav_glyphs)
            Tab.Haptics -> rememberVectorPainter(Icons.Filled.Vibration)
            Tab.Flashlight -> rememberVectorPainter(Icons.Filled.FlashlightOn)
            Tab.Visuals -> rememberVectorPainter(Icons.Filled.Layers)
            else -> rememberVectorPainter(Icons.Default.Settings)
        }

        val text = when (tab) {
            Tab.Glyphs -> stringResource(R.string.glyphs_disabled)
            Tab.Haptics -> stringResource(R.string.haptics_disabled)
            Tab.Flashlight -> stringResource(R.string.flashlight_disabled)
            else -> stringResource(R.string.feature_disabled)
        }

        Icon(
            painter = icon,
            contentDescription = null,
            modifier = Modifier
                .size(120.dp)
                .alpha(0.2f),
            tint = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = text,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
        )
    }
}

@Composable
fun ExpressiveColorPicker(
    selectedColor: Color,
    onColorSelected: (Color) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = listOf(
        Color.White,
        Color(0xFFC8102E), // Nothing Red
        Color(0xFF4CAF50), // Green
        Color(0xFF00FF00), // Pure Green
        Color(0xFF002F6C), // Nothing Blue
        Color(0xFFFF5722), // Deep Orange
        Color(0xFFFFAA00), // Amber
        Color(0xFFFFC700), // Nothing Yellow
        Color(0xFFFFFF00), // Pure Yellow
        Color(0xFF9C27B0), // Purple
        Color(0xFFFF00FC), // Pink
        Color(0xFF00E3FF), // Cyan
        Color(0xFF607D8B), // Blue Grey
        Color.Black,
    )

    val itemsPerRow = (colors.size + 1) / 2
    val chunkedColors = colors.chunked(itemsPerRow)
    val uiAmp = LocalUIAmplitude.current // E.g., 1.0f base

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        chunkedColors.forEach { rowColors ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowColors.forEach { color ->
                    val isSelected = color == selectedColor
                    val interactionSource = remember { MutableInteractionSource() }
                    val isHovered by interactionSource.collectIsHoveredAsState()

                    // Replaced interactionSource with our own instant state
                    var isActuallyPressed by remember { mutableStateOf(false) }

                    var visuallyPressed by remember { mutableStateOf(false) }
                    var pressStartTime by remember { mutableLongStateOf(0L) }

                    LaunchedEffect(isActuallyPressed) {
                        if (isActuallyPressed) {
                            pressStartTime = System.currentTimeMillis()
                            visuallyPressed = true
                        } else {
                            val elapsedTime = System.currentTimeMillis() - pressStartTime
                            if (elapsedTime < 150L) {
                                delay(150L - elapsedTime)
                            }
                            visuallyPressed = false
                        }
                    }

                    // 1. Calculate the base target weight depending on selection, press state, and hover state
                    val baseTargetWeight = when {
                        isSelected && visuallyPressed -> 2.5f
                        isSelected && isHovered -> 3.2f
                        isSelected -> 3.0f
                        visuallyPressed -> 2.0f
                        isHovered -> 1.4f
                        else -> 1.0f
                    }

                    // 2. Animate just the base state transition with the spring
                    val animatedBaseWeight by animateFloatAsState(
                        targetValue = baseTargetWeight,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        ),
                        label = "color_weight"
                    )

                    // 3. Apply uiAmp dynamically to the final weight
                    // (Using a baseline of 1.0f so it scales cleanly without lagging behind the spring)
                    val animatedWeight = 1.0f + (animatedBaseWeight - 1.0f) * uiAmp

                    val view = LocalView.current

                    Box(
                        modifier = Modifier
                            .weight(animatedWeight)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(color, CircleShape)
                            .hoverable(interactionSource)
                            .then(
                                if (isSelected) Modifier.border(
                                    width = 3.dp,
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = CircleShape
                                ) else Modifier.border(
                                    width = 1.dp,
                                    color = Color.Gray.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                            )
                            // Use pointerInput instead of clickable for zero-latency touches
                            .pointerInput(color) {
                                detectTapGestures(
                                    onPress = {
                                        // Instantly true when finger touches screen
                                        isActuallyPressed = true

                                        // Wait for the finger to lift off or cancel
                                        val released = tryAwaitRelease()

                                        isActuallyPressed = false

                                        // If it was a proper tap (not dragged away), trigger the selection
                                        if (released) {
                                            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                                            onColorSelected(color)
                                        }
                                    }
                                )
                            }
                    )
                }
            }
        }
    }
}

@Composable
fun RowScope.FineTuneButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    var isAnimating by remember { mutableStateOf(false) }
    val view = LocalView.current

    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collectLatest { interaction ->
            when (interaction) {
                is PressInteraction.Press -> isAnimating = true
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    delay(100.milliseconds)
                    isAnimating = false
                }
            }
        }
    }

    val animatedWeight by animateFloatAsState(
        targetValue = if (isAnimating) 1.25f else 1.0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium),
        label = "weight"
    )

    val containerColor by animateColorAsState(
        targetValue = if (isAnimating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        label = "color"
    )

    Surface(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
            onClick()
        },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier = modifier
            .weight(animatedWeight)
            .height(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isAnimating) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun AppUpdateRibbon(
    content: AppRibbonContent,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current

    val isWelcome = content is AppRibbonContent.Welcome
    val ribbonBg = if (isWelcome) Color(0xFF002F6C) else Color(0xFFC8102E)
    val buttonBg = if (isWelcome) Color(0xFF001D43) else Color(0xFF7D0014)
    val textColor = Color.White
    val accentTextColor = if (isWelcome) Color(0xFFB3D9FF) else Color(0xFFFFB3B3)

    val isPureBlack = MaterialTheme.colorScheme.background == Color.Black
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = ribbonBg,
        tonalElevation = if (isPureBlack) 0.dp else 6.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Icon(
                    imageVector = Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(20.dp)
                )

                Column {
                    when (content) {
                        is AppRibbonContent.Welcome -> {
                            Text(
                                text = stringResource(R.string.welcome_to_version, content.versionName),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentTextColor
                            )
                            Text(
                                text = stringResource(R.string.click_to_see_changelog),
                                style = MaterialTheme.typography.labelMedium,
                                color = textColor
                            )
                        }
                        is AppRibbonContent.Update -> when (val status = content.status) {
                            is MainViewModel.AppUpdateStatus.Available -> {
                                Text(
                                    text = stringResource(R.string.update_available_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentTextColor
                                )
                                Text(
                                    text = "v${status.version}",
                                    style = TextStyle(
                                        fontFamily = NTypeFontFamily,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = textColor
                                )
                            }
                            is MainViewModel.AppUpdateStatus.Downloading -> {
                                val percent = (status.progress * 100).toInt()
                                Text(
                                    text = stringResource(R.string.update_downloading, percent),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = textColor
                                )
                                LinearProgressIndicator(
                                    progress = { status.progress },
                                    modifier = Modifier
                                        .fillMaxWidth(0.6f)
                                        .height(4.dp)
                                        .padding(top = 4.dp),
                                    color = textColor,
                                    trackColor = buttonBg
                                )
                            }
                            else -> Unit
                        }
                    }
                }
            }

            when (content) {
                is AppRibbonContent.Welcome -> {
                    Spacer(modifier = Modifier.width(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                content.onChangelogClick()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = buttonBg,
                                contentColor = textColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.see_changelog),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }

                        IconButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                content.onDismiss()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = textColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                is AppRibbonContent.Update -> {
                    val status = content.status
                    if (status is MainViewModel.AppUpdateStatus.Available) {
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                content.onUpdateClick(status)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = buttonBg,
                                contentColor = textColor
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.update_now),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = textColor
                            )
                        }
                    }
                }
            }
        }
    }
}

sealed interface AppRibbonContent {
    data class Update(
        val status: MainViewModel.AppUpdateStatus,
        val onUpdateClick: (MainViewModel.AppUpdateStatus.Available) -> Unit
    ) : AppRibbonContent

    data class Welcome(
        val versionName: String,
        val onChangelogClick: () -> Unit,
        val onDismiss: () -> Unit
    ) : AppRibbonContent
}

@Composable
fun RowScope.GradientSwatchTile(
    colors: List<Color>,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiAmp = LocalUIAmplitude.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    var isActuallyPressed by remember { mutableStateOf(false) }
    var visuallyPressed by remember { mutableStateOf(false) }
    var pressStartTime by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isActuallyPressed) {
        if (isActuallyPressed) {
            pressStartTime = System.currentTimeMillis()
            visuallyPressed = true
        } else {
            val elapsedTime = System.currentTimeMillis() - pressStartTime
            if (elapsedTime < 150L) delay(150L - elapsedTime)
            visuallyPressed = false
        }
    }

    val baseTargetWeight = when {
        isSelected && visuallyPressed -> 2.5f
        isSelected && isHovered -> 3.2f
        isSelected -> 3.0f
        visuallyPressed -> 2.0f
        isHovered -> 1.4f
        else -> 1.0f
    }
    val animatedBaseWeight by animateFloatAsState(
        targetValue = baseTargetWeight,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "gradient_swatch_weight"
    )
    val animatedWeight = 1.0f + (animatedBaseWeight - 1.0f) * uiAmp

    Box(
        modifier = modifier
            .weight(animatedWeight)
            .height(42.dp)
            .clip(CircleShape)
            .background(
                brush = Brush.linearGradient(colors = colors),
                shape = CircleShape
            )
            .hoverable(interactionSource)
            .border(
                width = if (isSelected) 3.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.3f),
                shape = CircleShape
            )
            .pointerInput(colors) {
                detectTapGestures(
                    onPress = {
                        isActuallyPressed = true
                        val released = tryAwaitRelease()
                        isActuallyPressed = false
                        if (released) {
                            view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                            onClick()
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (onDelete != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 4.dp, top = 4.dp)
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
    }
}

@Composable
fun GradientSwatchPicker(
    gradients: List<com.better.nothing.music.vizualizer.model.VisualizerGradient>,
    activeGradientId: String,
    onGradientSelected: (String) -> Unit,
    onAddGradientClick: () -> Unit,
    onDeleteGradient: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val itemsPerRow = 4

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        gradients.chunked(itemsPerRow).forEachIndexed { rowIndex, rowGradients ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowGradients.forEach { grad ->
                    val isSelected = grad.id == activeGradientId
                    val isCustom = !grad.id.startsWith("preset_")
                    GradientSwatchTile(
                        colors = grad.colors.map { Color(it) },
                        isSelected = isSelected,
                        onClick = { onGradientSelected(grad.id) },
                        onDelete = if (isCustom) { { onDeleteGradient(grad.id) } } else null,
                    )
                }
                if (rowIndex == gradients.chunked(itemsPerRow).lastIndex && rowGradients.size < itemsPerRow) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.5f), CircleShape)
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape)
                            .clickable { onAddGradientClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.create_gradient),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    val emptySlots = itemsPerRow - 1 - rowGradients.size
                    repeat(emptySlots) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        if (gradients.size % itemsPerRow == 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceBright.copy(alpha = 0.5f), CircleShape)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), CircleShape)
                        .clickable { onAddGradientClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.create_gradient),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                repeat(itemsPerRow - 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
fun CreateGradientDialog(
    onDismissRequest: () -> Unit,
    onGradientCreated: (List<Int>) -> Unit
) {
    var colorStops by remember {
        mutableStateOf(
            listOf(
                Color(0xFFD71921),
                Color(0xFF00E3FF)
            )
        )
    }
    var selectedStopIndex by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = {
            Text(
                text = stringResource(R.string.create_custom_gradient),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(androidx.compose.ui.graphics.Brush.horizontalGradient(colorStops))
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                )

                Text(
                    text = stringResource(R.string.color_stops_format, colorStops.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    colorStops.forEachIndexed { index, color ->
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (index == selectedStopIndex) 3.dp else 1.dp,
                                    color = if (index == selectedStopIndex) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.3f),
                                    shape = CircleShape
                                )
                                .clickable { selectedStopIndex = index }
                        )
                    }

                    if (colorStops.size < 5) {
                        IconButton(
                            onClick = {
                                if (colorStops.size < 5) {
                                    val newStops = colorStops.toMutableList()
                                    newStops.add(Color.Yellow)
                                    colorStops = newStops
                                    selectedStopIndex = newStops.lastIndex
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.AddCircle, contentDescription = stringResource(R.string.add_color_stop))
                        }
                    }

                    if (colorStops.size > 2) {
                        IconButton(
                            onClick = {
                                if (colorStops.size > 2) {
                                    val newStops = colorStops.toMutableList()
                                    newStops.removeAt(selectedStopIndex)
                                    colorStops = newStops
                                    selectedStopIndex = selectedStopIndex.coerceAtMost(newStops.lastIndex)
                                }
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.RemoveCircle, contentDescription = stringResource(R.string.remove_color_stop))
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = {
                            val newIndex = selectedStopIndex - 1
                            if (newIndex >= 0) {
                                val newStops = colorStops.toMutableList()
                                newStops.add(newIndex, newStops.removeAt(selectedStopIndex))
                                colorStops = newStops
                                selectedStopIndex = newIndex
                            }
                        },
                        enabled = selectedStopIndex > 0
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.move_color_stop_left)
                        )
                    }
                    Text(
                        text = stringResource(R.string.pick_color_stop_format, selectedStopIndex + 1),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    IconButton(
                        onClick = {
                            val newIndex = selectedStopIndex + 1
                            if (newIndex < colorStops.size) {
                                val newStops = colorStops.toMutableList()
                                newStops.add(newIndex, newStops.removeAt(selectedStopIndex))
                                colorStops = newStops
                                selectedStopIndex = newIndex
                            }
                        },
                        enabled = selectedStopIndex < colorStops.lastIndex
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = stringResource(R.string.move_color_stop_right)
                        )
                    }
                }
                ExpressiveColorPicker(
                    selectedColor = colorStops[selectedStopIndex],
                    onColorSelected = { selectedColor ->
                        val newStops = colorStops.toMutableList()
                        newStops[selectedStopIndex] = selectedColor
                        colorStops = newStops
                    }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onGradientCreated(colorStops.map { it.toArgb() })
                    onDismissRequest()
                }
            ) {
                Text(stringResource(R.string.dialog_set))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(stringResource(R.string.dialog_cancel))
            }
        }
    )
}




