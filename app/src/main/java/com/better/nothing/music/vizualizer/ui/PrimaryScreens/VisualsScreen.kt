package com.better.nothing.music.vizualizer.ui.PrimaryScreens

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AppBlocking
import androidx.compose.material.icons.filled.BlurCircular
import androidx.compose.material.icons.filled.BorderOuter
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.better.nothing.music.vizualizer.BuildConfig
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.ui.CardHeader
import com.better.nothing.music.vizualizer.ui.ExpandableExpressiveCard
import com.better.nothing.music.vizualizer.ui.ExpressiveCard
import com.better.nothing.music.vizualizer.ui.ExpressiveSwitch
import com.better.nothing.music.vizualizer.ui.ExpressiveSplitButton
import com.better.nothing.music.vizualizer.ui.ExpressiveColorPicker
import com.better.nothing.music.vizualizer.ui.ExpressiveSlider
import com.better.nothing.music.vizualizer.ui.FineTuneButton
import com.better.nothing.music.vizualizer.ui.IndicatorPill
import com.better.nothing.music.vizualizer.ui.ShowMoreSlidersSubCard
import com.better.nothing.music.vizualizer.ui.LocalAppSpacing
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.VisualizerStyle
import com.better.nothing.music.vizualizer.ui.ScreenTitle
import com.better.nothing.music.vizualizer.ui.screenTopInset
import com.better.nothing.music.vizualizer.ui.LinkCard

@Composable
fun VisualsScreen(
    viewModel: MainViewModel,
    overlayEnabled: Boolean,
    onOverlayEnabledChanged: (Boolean) -> Unit,
    onOverlayPermissionRequest: () -> Unit,
    onOpenAppBlacklist: () -> Unit,
    padding: PaddingValues = PaddingValues(),
) {
    val context = LocalContext.current
    val overlayWidth by viewModel.overlayWidth.collectAsStateWithLifecycle()
    val overlayHeight by viewModel.overlayHeight.collectAsStateWithLifecycle()
    val overlayHeightBottom by viewModel.overlayHeightBottom.collectAsStateWithLifecycle()
    val overlayYOffset by viewModel.overlayYOffset.collectAsStateWithLifecycle()
    val overlaySensitivity by viewModel.overlaySensitivity.collectAsStateWithLifecycle()
    val overlaySensitivityBottom by viewModel.overlaySensitivityBottom.collectAsStateWithLifecycle()
    val overlayGlowBlurRadius by viewModel.overlayGlowBlurRadius.collectAsStateWithLifecycle()
    val overlayGlowSmooth by viewModel.overlayGlowSmooth.collectAsStateWithLifecycle()
    val overlayTopEnabled by viewModel.overlayTopEnabled.collectAsStateWithLifecycle()
    val overlayBottomEnabled by viewModel.overlayBottomEnabled.collectAsStateWithLifecycle()
    val overlayColor by viewModel.overlayColor.collectAsStateWithLifecycle()
    val overlayStyle by viewModel.overlayStyle.collectAsStateWithLifecycle()
    val overlayOpacity by viewModel.overlayOpacity.collectAsStateWithLifecycle()
    val overlayBarCount by viewModel.overlayBarCount.collectAsStateWithLifecycle()
    
    val edgeVisualizerEnabled by viewModel.edgeVisualizerEnabled.collectAsStateWithLifecycle()
    val edgeThickness by viewModel.edgeThickness.collectAsStateWithLifecycle()
    val edgeSensitivity by viewModel.edgeSensitivity.collectAsStateWithLifecycle()
    val edgeGlowBlurRadius by viewModel.edgeGlowBlurRadius.collectAsStateWithLifecycle()
    val edgeGlowSmooth by viewModel.edgeGlowSmooth.collectAsStateWithLifecycle()
    val edgeBarCountHoriz by viewModel.edgeBarCountHoriz.collectAsStateWithLifecycle()
    val edgeCornerRadius by viewModel.edgeCornerRadius.collectAsStateWithLifecycle()
    val edgeTopEnabled by viewModel.edgeTopEnabled.collectAsStateWithLifecycle()
    val edgeBottomEnabled by viewModel.edgeBottomEnabled.collectAsStateWithLifecycle()
    val edgeColor by viewModel.edgeColor.collectAsStateWithLifecycle()
    val edgeStyle by viewModel.edgeStyle.collectAsStateWithLifecycle()
    val edgeOpacity by viewModel.edgeOpacity.collectAsStateWithLifecycle()
    
    val lensEnabled by viewModel.lensVisualizerEnabled.collectAsStateWithLifecycle()
    val lensRadius by viewModel.lensVisualizerRadius.collectAsStateWithLifecycle()
    val lensWidth by viewModel.lensVisualizerWidth.collectAsStateWithLifecycle()
    val lensX by viewModel.lensVisualizerX.collectAsStateWithLifecycle()
    val lensY by viewModel.lensVisualizerY.collectAsStateWithLifecycle()
    val lensBarWidth by viewModel.lensVisualizerBarWidth.collectAsStateWithLifecycle()
    val lensMaxHeight by viewModel.lensVisualizerMaxHeight.collectAsStateWithLifecycle()
    val lensBarCount by viewModel.lensVisualizerBarCount.collectAsStateWithLifecycle()
    val lensSensitivity by viewModel.lensVisualizerSensitivity.collectAsStateWithLifecycle()
    val lensGlowBlurRadius by viewModel.lensGlowBlurRadius.collectAsStateWithLifecycle()
    val lensGlowSmooth by viewModel.lensGlowSmooth.collectAsStateWithLifecycle()
    val lensColor by viewModel.lensColor.collectAsStateWithLifecycle()
    val lensStyle by viewModel.lensStyle.collectAsStateWithLifecycle()
    val lensOpacity by viewModel.lensOpacity.collectAsStateWithLifecycle()
    val emulateHdrOpacity by viewModel.emulateHdrOpacity.collectAsStateWithLifecycle()

    val colorType by viewModel.visualizerColorType.collectAsStateWithLifecycle()
    val visualizerGradients by viewModel.visualizerGradients.collectAsStateWithLifecycle()
    val overlayGradientId by viewModel.overlayGradientId.collectAsStateWithLifecycle()
    val edgeGradientId by viewModel.edgeGradientId.collectAsStateWithLifecycle()
    val lensGradientId by viewModel.lensGradientId.collectAsStateWithLifecycle()
    val gradientSpinToBeat by viewModel.gradientSpinToBeat.collectAsStateWithLifecycle()
    val gradientSmoothness by viewModel.gradientSmoothness.collectAsStateWithLifecycle()
    var showCreateGradientDialog by remember { mutableStateOf(false) }
    var createGradientTarget by remember { mutableStateOf(GradientTarget.OVERLAY) }
    var showAlbumArtPermissionDialog by remember { mutableStateOf(false) }

    val availableColorTypes = remember {
        if (com.better.nothing.music.vizualizer.BuildConfig.SUPPORTS_NOTIFICATION_LISTENER) {
            listOf("solid", "gradient", "album_art")
        } else {
            listOf("solid", "gradient")
        }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .screenTopInset()
            .padding(horizontal = LocalAppSpacing.current.edge)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        ScreenTitle(text = stringResource(R.string.tab_visuals))

        LinkCard(
            title = stringResource(R.string.app_blacklist_title),
            subtitle = stringResource(R.string.app_blacklist_subtitle),
            icon = Icons.Default.AppBlocking,
            onClick = onOpenAppBlacklist
        )

        var expandedCardId by rememberSaveable { mutableStateOf<String?>(null) }

        var isOverlayMoreExpanded by rememberSaveable { mutableStateOf(false) }
        var isEdgeMoreExpanded by rememberSaveable { mutableStateOf(false) }
        var isLensMoreExpanded by rememberSaveable { mutableStateOf(false) }

        // ── NavbarViz Visualizer ──────────────────────────────────────────────
        ExpandableExpressiveCard(
            title = stringResource(R.string.navbarviz),
            icon = Icons.Default.Layers,
            expanded = expandedCardId == "navbarviz",
            onExpandedChange = { expandedCardId = if (it) "navbarviz" else null },
            trailingContent = {
                ExpressiveSwitch(
                    checked = overlayEnabled,
                    onCheckedChange = onOverlayEnabledChanged
                )
            }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    OverlayMoreSliders(
                        viewModel = viewModel,
                        isExpanded = isOverlayMoreExpanded,
                        onToggle = { isOverlayMoreExpanded = !isOverlayMoreExpanded },
                        overlayWidth = overlayWidth,
                        overlayYOffset = overlayYOffset,
                        overlayTopEnabled = overlayTopEnabled,
                        overlayHeight = overlayHeight,
                        overlayBottomEnabled = overlayBottomEnabled,
                        overlayHeightBottom = overlayHeightBottom,
                        overlayBarCount = overlayBarCount
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.visualizer_style),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSplitButton(
                        items = VisualizerStyle.entries.toList(),
                        selectedItem = overlayStyle,
                        onItemSelection = { viewModel.setOverlayStyle(it) },
                        labelProvider = { stringResource(it.labelRes) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.visualizer_opacity),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${(overlayOpacity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    VisualSlider(
                        value = overlayOpacity,
                        onValueChange = { viewModel.setOverlayOpacity(it) },
                        valueRange = 0f..1f,
                        fineTuneStep = 0.05f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.visualizer_color),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSplitButton(
                        items = availableColorTypes,
                        selectedItem = colorType,
                        onItemSelection = { type ->
                            if (type == "album_art" && !NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) {
                                showAlbumArtPermissionDialog = true
                            } else {
                                viewModel.setVisualizerColorType(type)
                            }
                        },
                        labelProvider = {
                            when (it) {
                                "solid" -> stringResource(R.string.color_solid)
                                "gradient" -> stringResource(R.string.color_gradient)
                                else -> stringResource(R.string.color_album_art)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(
                        visible = colorType == "solid" || colorType == "album_art",
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (colorType == "album_art") {
                                Text(
                                    text = stringResource(R.string.album_art_fallback_color),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            ExpressiveColorPicker(
                                selectedColor = overlayColor,
                                onColorSelected = { viewModel.setOverlayColor(it) }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = colorType == "gradient",
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            com.better.nothing.music.vizualizer.ui.GradientSwatchPicker(
                                gradients = visualizerGradients,
                                activeGradientId = overlayGradientId,
                                onGradientSelected = { viewModel.setOverlayGradientId(it) },
                                onAddGradientClick = {
                                    createGradientTarget = GradientTarget.OVERLAY
                                    showCreateGradientDialog = true
                                },
                                onDeleteGradient = { viewModel.deleteCustomGradient(it) }
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.spin_to_the_beat),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                ExpressiveSwitch(
                                    checked = gradientSpinToBeat,
                                    onCheckedChange = { viewModel.setGradientSpinToBeat(it) }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = stringResource(R.string.gradient_smoothness),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(R.string.needs_more_processing),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${(gradientSmoothness * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            VisualSlider(
                                value = gradientSmoothness,
                                onValueChange = { viewModel.setGradientSmoothness(it) },
                                valueRange = 0f..1f,
                                fineTuneStep = 0.05f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = overlayStyle == VisualizerStyle.GLOW,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.glow_blur),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${overlayGlowBlurRadius.toInt()}px",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            VisualSlider(
                                value = overlayGlowBlurRadius,
                                onValueChange = { viewModel.setOverlayGlowBlurRadius(it) },
                                valueRange = 0f..60f,
                                fineTuneStep = 1f,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = stringResource(R.string.glow_smooth_curve),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(R.string.needs_more_processing),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ExpressiveSwitch(
                                    checked = overlayGlowSmooth,
                                    onCheckedChange = { viewModel.setOverlayGlowSmooth(it) }
                                )
                            }
                        }
                    }

                }
            }
        

        // ── Edge Visualizer ──────────────────────────────────────────────
        ExpandableExpressiveCard(
            title = stringResource(R.string.edge_visualizer),
            icon = Icons.Default.BorderOuter,
            expanded = expandedCardId == "edge",
            onExpandedChange = { expandedCardId = if (it) "edge" else null },
            trailingContent = {
                ExpressiveSwitch(
                    checked = edgeVisualizerEnabled,
                    onCheckedChange = { viewModel.setEdgeVisualizerEnabled(it) }
                )
            }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.edge_bar_height),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${edgeThickness}dp",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    VisualSlider(
                        value = edgeThickness.toFloat(),
                        onValueChange = { viewModel.setEdgeThickness(it.toInt()) },
                        valueRange = 1f..128f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

                    EdgeMoreSliders(
                        viewModel = viewModel,
                        isExpanded = isEdgeMoreExpanded,
                        onToggle = { isEdgeMoreExpanded = !isEdgeMoreExpanded },
                        edgeCornerRadius = edgeCornerRadius,
                        edgeBarCountHoriz = edgeBarCountHoriz,
                        edgeTopEnabled = edgeTopEnabled,
                        edgeBottomEnabled = edgeBottomEnabled
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.visualizer_style),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSplitButton(
                        items = VisualizerStyle.entries.toList(),
                        selectedItem = edgeStyle,
                        onItemSelection = { viewModel.setEdgeStyle(it) },
                        labelProvider = { stringResource(it.labelRes) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.visualizer_opacity),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${(edgeOpacity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    VisualSlider(
                        value = edgeOpacity,
                        onValueChange = { viewModel.setEdgeOpacity(it) },
                        valueRange = 0f..1f,
                        fineTuneStep = 0.05f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.visualizer_color),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSplitButton(
                        items = availableColorTypes,
                        selectedItem = colorType,
                        onItemSelection = { type ->
                            if (type == "album_art" && !NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) {
                                showAlbumArtPermissionDialog = true
                            } else viewModel.setVisualizerColorType(type)
                        },
                        labelProvider = { if (it == "solid") stringResource(R.string.color_solid) else if (it == "gradient") stringResource(R.string.color_gradient) else stringResource(R.string.color_album_art) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(
                        visible = colorType == "solid" || colorType == "album_art",
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        ExpressiveColorPicker(
                            selectedColor = edgeColor,
                            onColorSelected = { viewModel.setEdgeColor(it) }
                        )
                    }

                    AnimatedVisibility(
                        visible = colorType == "gradient",
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        com.better.nothing.music.vizualizer.ui.GradientSwatchPicker(
                            gradients = visualizerGradients,
                            activeGradientId = edgeGradientId,
                            onGradientSelected = { viewModel.setEdgeGradientId(it) },
                            onAddGradientClick = {
                                createGradientTarget = GradientTarget.EDGE
                                showCreateGradientDialog = true
                            },
                            onDeleteGradient = { viewModel.deleteCustomGradient(it) }
                        )
                    }

                    AnimatedVisibility(
                        visible = edgeStyle == VisualizerStyle.GLOW,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.glow_blur),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${edgeGlowBlurRadius.toInt()}px",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            VisualSlider(
                                value = edgeGlowBlurRadius,
                                onValueChange = { viewModel.setEdgeGlowBlurRadius(it) },
                                valueRange = 0f..60f,
                                fineTuneStep = 1f,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = stringResource(R.string.glow_smooth_curve),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(R.string.needs_more_processing),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ExpressiveSwitch(
                                    checked = edgeGlowSmooth,
                                    onCheckedChange = { viewModel.setEdgeGlowSmooth(it) }
                                )
                            }
                        }
                    }

                }
            }
        

        // ── Lens Visualizer ──────────────────────────────────────────────
        ExpandableExpressiveCard(
            title = stringResource(R.string.lens_visualizer),
            icon = Icons.Default.BlurCircular,
            expanded = expandedCardId == "lens",
            onExpandedChange = { expandedCardId = if (it) "lens" else null },
            trailingContent = {
                ExpressiveSwitch(
                    checked = lensEnabled,
                    onCheckedChange = { viewModel.setLensVisualizerEnabled(it) }
                )
            }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                    Spacer(modifier = Modifier.height(4.dp))
                    LensMoreSliders(
                        viewModel = viewModel,
                        isExpanded = isLensMoreExpanded,
                        onToggle = { isLensMoreExpanded = !isLensMoreExpanded },
                        lensRadius = lensRadius,
                        lensWidth = lensWidth,
                        lensX = lensX,
                        lensY = lensY,
                        lensBarWidth = lensBarWidth,
                        lensMaxHeight = lensMaxHeight,
                        lensBarCount = lensBarCount
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.visualizer_style),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSplitButton(
                        items = VisualizerStyle.entries.toList(),
                        selectedItem = lensStyle,
                        onItemSelection = { viewModel.setLensStyle(it) },
                        labelProvider = { stringResource(it.labelRes) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.visualizer_opacity),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${(lensOpacity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    VisualSlider(
                        value = lensOpacity,
                        onValueChange = { viewModel.setLensOpacity(it) },
                        valueRange = 0f..1f,
                        fineTuneStep = 0.05f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.visualizer_color),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSplitButton(
                        items = availableColorTypes,
                        selectedItem = colorType,
                        onItemSelection = { type ->
                            if (type == "album_art" && !NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) {
                                showAlbumArtPermissionDialog = true
                            } else viewModel.setVisualizerColorType(type)
                        },
                        labelProvider = { if (it == "solid") stringResource(R.string.color_solid) else if (it == "gradient") stringResource(R.string.color_gradient) else stringResource(R.string.color_album_art) },
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(
                        visible = colorType == "solid" || colorType == "album_art",
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        ExpressiveColorPicker(
                            selectedColor = lensColor,
                            onColorSelected = { viewModel.setLensColor(it) }
                        )
                    }

                    AnimatedVisibility(
                        visible = colorType == "gradient",
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        com.better.nothing.music.vizualizer.ui.GradientSwatchPicker(
                            gradients = visualizerGradients,
                            activeGradientId = lensGradientId,
                            onGradientSelected = { viewModel.setLensGradientId(it) },
                            onAddGradientClick = {
                                createGradientTarget = GradientTarget.LENS
                                showCreateGradientDialog = true
                            },
                            onDeleteGradient = { viewModel.deleteCustomGradient(it) }
                        )
                    }

                    AnimatedVisibility(
                        visible = lensStyle == VisualizerStyle.GLOW,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.glow_blur),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${lensGlowBlurRadius.toInt()}px",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            VisualSlider(
                                value = lensGlowBlurRadius,
                                onValueChange = { viewModel.setLensGlowBlurRadius(it) },
                                valueRange = 0f..60f,
                                fineTuneStep = 1f,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = stringResource(R.string.glow_smooth_curve),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = stringResource(R.string.needs_more_processing),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ExpressiveSwitch(
                                    checked = lensGlowSmooth,
                                    onCheckedChange = { viewModel.setLensGlowSmooth(it) }
                                )
                            }
                        }
                    }

                }
            }

        AnimatedVisibility(
            visible = overlayEnabled || edgeVisualizerEnabled || lensEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            ExpandableExpressiveCard(
                title = stringResource(R.string.emulate_hdr_title),
                icon = Icons.Default.Brightness4,
                expanded = expandedCardId == "hdr",
                onExpandedChange = { expandedCardId = if (it) "hdr" else null }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.emulate_hdr_description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.hdr_intensity),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${(emulateHdrOpacity * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    VisualSlider(
                        value = emulateHdrOpacity,
                        onValueChange = { viewModel.setEmulateHdrOpacity(it) },
                        valueRange = 0f..0.5f,
                        fineTuneStep = 0.01f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        if (showAlbumArtPermissionDialog) {
            AlertDialog(
                onDismissRequest = { showAlbumArtPermissionDialog = false },
                title = { Text(stringResource(R.string.album_art_permission_title)) },
                text = { Text(stringResource(R.string.album_art_permission_message)) },
                confirmButton = {
                    TextButton(onClick = {
                        showAlbumArtPermissionDialog = false
                        viewModel.setVisualizerColorType("album_art")
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }) { Text(stringResource(R.string.album_art_permission_continue)) }
                },
                dismissButton = {
                    TextButton(onClick = { showAlbumArtPermissionDialog = false }) {
                        Text(stringResource(R.string.close))
                    }
                }
            )
        }

        
        if (showCreateGradientDialog) {
            com.better.nothing.music.vizualizer.ui.CreateGradientDialog(
                onDismissRequest = { showCreateGradientDialog = false },
                onGradientCreated = { colors ->
                    val id = viewModel.addCustomGradient(colors)
                    when (createGradientTarget) {
                        GradientTarget.OVERLAY -> viewModel.setOverlayGradientId(id)
                        GradientTarget.EDGE -> viewModel.setEdgeGradientId(id)
                        GradientTarget.LENS -> viewModel.setLensGradientId(id)
                    }
                }
            )
        }

        Spacer(modifier = Modifier.height(85.dp))
    }
}

private fun Int.divideByToOne(): Float = this.toFloat()

private enum class GradientTarget { OVERLAY, EDGE, LENS }

@Composable
private fun VisualSliderWithFineTune(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ExpressiveSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(-10, -1, 1, 10).forEach { amount ->
                FineTuneButton(
                    label = if (amount > 0) "+$amount" else "$amount",
                    onClick = { onValueChange((value + amount).coerceIn(valueRange)) }
                )
            }
        }
    }
}

@Composable
private fun VisualSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    fineTuneStep: Float = 1f,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FineTuneButton(
            label = if (fineTuneStep < 0.1f) "-1%" else if (fineTuneStep < 1f) "-$fineTuneStep" else "-${fineTuneStep.toInt()}",
            onClick = { onValueChange((value - fineTuneStep).coerceIn(valueRange)) }
        )
        ExpressiveSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(3f)
        )
        FineTuneButton(
            label = if (fineTuneStep < 0.1f) "+1%" else if (fineTuneStep < 1f) "+$fineTuneStep" else "+${fineTuneStep.toInt()}",
            onClick = { onValueChange((value + fineTuneStep).coerceIn(valueRange)) }
        )
    }
}

@Composable
private fun OverlayMoreSliders(
    viewModel: MainViewModel,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    overlayWidth: Int,
    overlayYOffset: Int,
    overlayTopEnabled: Boolean,
    overlayHeight: Int,
    overlayBottomEnabled: Boolean,
    overlayHeightBottom: Int,
    overlayBarCount: Int
) {
    ShowMoreSlidersSubCard(
        title = stringResource(R.string.configure),
        isExpanded = isExpanded,
        onToggle = onToggle
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.overlay_width),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${overlayWidth}dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = overlayWidth.toFloat(),
                onValueChange = { viewModel.setOverlayWidth(it.toInt()) },
                valueRange = 40f..600f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.vertical_position),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${overlayYOffset}dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = overlayYOffset.toFloat(),
                onValueChange = { viewModel.setOverlayYOffset(it.toInt()) },
                valueRange = -300f..300f,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.top_edge_overlay),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                ExpressiveSwitch(
                    checked = overlayTopEnabled,
                    onCheckedChange = { viewModel.setOverlayTopEnabled(it) }
                )
            }

            if (overlayTopEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.bar_height),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${overlayHeight}dp",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                VisualSlider(
                    value = overlayHeight.toFloat(),
                    onValueChange = { viewModel.setOverlayHeight(it.toInt()) },
                    valueRange = 1f..128f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.bottom_edge_overlay),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                ExpressiveSwitch(
                    checked = overlayBottomEnabled,
                    onCheckedChange = { viewModel.setOverlayBottomEnabled(it) }
                )
            }

            if (overlayBottomEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.bar_height),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "${overlayHeightBottom}dp",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                VisualSlider(
                    value = overlayHeightBottom.toFloat(),
                    onValueChange = { viewModel.setOverlayHeightBottom(it.toInt()) },
                    valueRange = 1f..128f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lens_bar_count),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$overlayBarCount",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = overlayBarCount.toFloat(),
                onValueChange = { viewModel.setOverlayBarCount(it.toInt()) },
                valueRange = 4f..48f,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(text = stringResource(R.string.done))
            }
    }
}

@Composable
private fun EdgeMoreSliders(
    viewModel: MainViewModel,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    edgeThickness: Int,
    edgeCornerRadius: Float,
    edgeBarCountHoriz: Int,
    edgeTopEnabled: Boolean,
    edgeBottomEnabled: Boolean
) {
    ShowMoreSlidersSubCard(
        title = stringResource(R.string.configure),
        isExpanded = isExpanded,
        onToggle = onToggle
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.edge_bar_height),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${edgeThickness}dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = edgeThickness.toFloat(),
                onValueChange = { viewModel.setEdgeThickness(it.toInt()) },
                valueRange = 1f..128f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.screen_corner_radius),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${edgeCornerRadius.toInt()}dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = edgeCornerRadius,
                onValueChange = { viewModel.setEdgeCornerRadius(it) },
                valueRange = 0f..100f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lens_bar_count),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "$edgeBarCountHoriz",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = edgeBarCountHoriz.toFloat(),
                onValueChange = { viewModel.setEdgeBarCount(it.toInt()) },
                valueRange = 4f..100f,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 4.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.top_edge_segment),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                ExpressiveSwitch(
                    checked = edgeTopEnabled,
                    onCheckedChange = { viewModel.setEdgeTopEnabled(it) }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.bottom_edge_segment),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                ExpressiveSwitch(
                    checked = edgeBottomEnabled,
                    onCheckedChange = { viewModel.setEdgeBottomEnabled(it) }
                )
            }

            Button(
                onClick = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(text = stringResource(R.string.done))
            }
    }
}

@Composable
private fun LensMoreSliders(
    viewModel: MainViewModel,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    lensRadius: Float,
    lensWidth: Float,
    lensX: Float,
    lensY: Float,
    lensBarWidth: Float,
    lensMaxHeight: Float,
    lensBarCount: Int
) {
    ShowMoreSlidersSubCard(
        title = stringResource(R.string.configure),
        isExpanded = isExpanded,
        onToggle = onToggle
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lens_radius),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${lensRadius.toInt()}dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = lensRadius,
                onValueChange = { viewModel.setLensVisualizerRadius(it) },
                valueRange = 2f..20f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.overlay_width),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${lensWidth.toInt()}dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = lensWidth,
                onValueChange = { viewModel.setLensVisualizerWidth(it) },
                valueRange = 0f..200f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.x_position),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${lensX.toInt()}px",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSliderWithFineTune(
                value = lensX,
                onValueChange = { viewModel.setLensVisualizerX(it) },
                valueRange = 0f..2000f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.y_position),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${lensY.toInt()}px",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSliderWithFineTune(
                value = lensY,
                onValueChange = { viewModel.setLensVisualizerY(it) },
                valueRange = -500f..3500f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lens_bar_width),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${lensBarWidth.toInt()}dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = lensBarWidth,
                onValueChange = { viewModel.setLensVisualizerBarWidth(it) },
                valueRange = 1f..10f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lens_max_height),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${lensMaxHeight.toInt()}dp",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = lensMaxHeight,
                onValueChange = { viewModel.setLensVisualizerMaxHeight(it) },
                valueRange = 5f..100f,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lens_bar_count),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${lensBarCount}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            VisualSlider(
                value = lensBarCount.divideByToOne(),
                onValueChange = { viewModel.setLensVisualizerBarCount(it.toInt()) },
                valueRange = 8f..48f,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onToggle,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            ) {
                Text(text = stringResource(R.string.done))
            }
    }
}
