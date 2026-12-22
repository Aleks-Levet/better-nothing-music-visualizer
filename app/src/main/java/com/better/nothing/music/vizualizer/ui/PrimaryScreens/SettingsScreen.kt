package com.better.nothing.music.vizualizer.ui.PrimaryScreens

import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.animation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.BuildConfig
import com.better.nothing.music.vizualizer.ui.MicrophoneMode
import com.better.nothing.music.vizualizer.model.DeviceProfile
import com.better.nothing.music.vizualizer.ui.ExpressiveSlider
import com.better.nothing.music.vizualizer.ui.BodyText
import com.better.nothing.music.vizualizer.ui.CardHeader
import com.better.nothing.music.vizualizer.ui.ExpandableExpressiveCard
import com.better.nothing.music.vizualizer.ui.ExpressiveSplitButton
import com.better.nothing.music.vizualizer.ui.ExpressiveSwitch
import com.better.nothing.music.vizualizer.ui.IndicatorPill
import com.better.nothing.music.vizualizer.ui.ShowMoreSlidersSubCard
import com.better.nothing.music.vizualizer.ui.LinkCard
import com.better.nothing.music.vizualizer.ui.LocalAppSpacing
import com.better.nothing.music.vizualizer.ui.MainViewModel
import com.better.nothing.music.vizualizer.ui.OptionTile
import com.better.nothing.music.vizualizer.ui.ScreenTitle
import com.better.nothing.music.vizualizer.service.IdleBreathingTileService
import com.better.nothing.music.vizualizer.ui.SecondaryScreens.BackupRestoreControls

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun SettingsScreen(
    viewModel: MainViewModel,
    idleBreathingEnabled: Boolean,
    onIdleBreathingEnabledChanged: (Boolean) -> Unit,
    idlePattern: String,
    onIdlePatternChanged: (String) -> Unit,
    padding: PaddingValues = PaddingValues(),
    isTablet: Boolean = false,
) {
    val uiAmplitudeSyncEnabled by viewModel.uiAmplitudeSyncEnabled.collectAsStateWithLifecycle()
    val idleBrightness by viewModel.idleBrightness.collectAsStateWithLifecycle()
    val idleBackgroundBrightness by viewModel.idleBackgroundBrightness.collectAsStateWithLifecycle()
    val idleAnimationSpeed by viewModel.idleAnimationSpeed.collectAsStateWithLifecycle()
    val expandIdleBreathingSettings by viewModel.expandIdleBreathingSettings.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()
    val idleBreathingBringIntoViewRequester = remember { BringIntoViewRequester() }

    val selectedTheme by viewModel.selectedTheme.collectAsStateWithLifecycle()
    val selectedFont by viewModel.selectedFont.collectAsStateWithLifecycle()
    val selectedDevice by viewModel.selectedDevice.collectAsStateWithLifecycle()
    val discordClicked by viewModel.discordClicked.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val restrictedLocales = listOf("hi", "ar", "ja", "ru", "zh")
    val currentLocale = configuration.locales[0].language
    val isRestrictedLocale = restrictedLocales.contains(currentLocale)
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    val devModeEnabled by viewModel.developerModeEnabled.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .padding(horizontal = LocalAppSpacing.current.edge)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))

        ScreenTitle(
            text = stringResource(R.string.settings_title),
            onLongPress = {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                viewModel.setDeveloperModeEnabled(!devModeEnabled)
            }
        )

        var expandedCardId by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(expandIdleBreathingSettings) {
            if (expandIdleBreathingSettings) {
                expandedCardId = "idle"
                delay(350)
                idleBreathingBringIntoViewRequester.bringIntoView()
                viewModel.consumeIdleBreathingSettingsExpansion()
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            LinkCard(
                title = stringResource(R.string.vizualizer_stats),
                subtitle = stringResource(R.string.vizualizer_stats_subtitle),
                icon = Icons.Default.BarChart,
                onClick = { viewModel.showStats() }
            )
        }

        // ── App Theme ───────────────────────────────────────────────────────
        ExpandableExpressiveCard(
            title = stringResource(R.string.app_theme),
            subtitle = stringResource(R.string.settings_subtitle_appearance),
            icon = Icons.Default.Palette,
            expanded = expandedCardId == "theme",
            onExpandedChange = { expandedCardId = if (it) "theme" else null }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                    // Typography
                    if (!isRestrictedLocale) {
                        ExpressiveSplitButton(
                            items = listOf("NDot", "NType", "Google Sans Flex"),
                            selectedItem = selectedFont,
                            onItemSelection = { viewModel.setSelectedFont(it) },
                            labelProvider = {
                                when (it) {
                                    "NDot" -> stringResource(R.string.font_ndot)
                                    "NType" -> stringResource(R.string.font_ntype)
                                    "Google Sans Flex" -> stringResource(R.string.font_google_sans)
                                    else -> it
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    AnimatedVisibility(
                        visible = selectedFont == "Google Sans Flex" || isRestrictedLocale,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        var isFontSettingsExpanded by rememberSaveable { mutableStateOf(false) }
                        val weight by viewModel.googleSansWeight.collectAsStateWithLifecycle()
                        val width by viewModel.googleSansWidth.collectAsStateWithLifecycle()
                        val slant by viewModel.googleSansSlant.collectAsStateWithLifecycle()
                        val rounding by viewModel.googleSansRounding.collectAsStateWithLifecycle()

                        ShowMoreSlidersSubCard(
                            modifier = Modifier.padding(top = 8.dp),
                            title = stringResource(R.string.font_google_sans),
                            isExpanded = isFontSettingsExpanded,
                            onToggle = { isFontSettingsExpanded = !isFontSettingsExpanded }
                        ) {
                            // Weight and Width Side by Side
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Weight Slider
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.gsans_weight_font_settings) + ": ${weight.toInt()}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    ExpressiveSlider(
                                        value = weight,
                                        onValueChange = { viewModel.setGoogleSansWeight(it) },
                                        valueRange = 100f..1000f,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Width Slider
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.gsans_width_font_settings) + ": ${width.toInt()}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    ExpressiveSlider(
                                        value = width,
                                        onValueChange = { viewModel.setGoogleSansWidth(it) },
                                        valueRange = 25f..150f,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            // Rounding and Slant Side by Side
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Rounding Slider
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.gsans_rounding_font_settings) + ": ${rounding.toInt()}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    ExpressiveSlider(
                                        value = rounding,
                                        onValueChange = { viewModel.setGoogleSansRounding(it) },
                                        valueRange = 0f..100f,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                // Slant Slider (Inverted: 0 on left, -20 on right)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.gsans_slant_font_settings) + ": ${slant.toInt()}°",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    ExpressiveSlider(
                                        value = -slant,
                                        onValueChange = { viewModel.setGoogleSansSlant(-it) },
                                        valueRange = 0f..20f,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            // Reset Button
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                IconButton(
                                    onClick = {
                                        view.performHapticFeedback(HapticFeedbackConstants.SEGMENT_TICK)
                                        viewModel.resetGoogleSansAxes()
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.RestartAlt,
                                        contentDescription = stringResource(R.string.reset_font_settings),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Theme Options
                    val themeOptions = listOf(
                        Triple(
                            "Default",
                            stringResource(R.string.theme_normal),
                            ImageVector.vectorResource(R.drawable.ic_notif_monochrome)
                        ),
                        Triple(
                            "Liquorice Black",
                            stringResource(R.string.theme_liquorice),
                            Icons.Default.DarkMode
                        ),
                        Triple(
                            "Nothing",
                            stringResource(R.string.theme_nothing),
                            ImageVector.vectorResource(R.drawable.ic_nav_glyphs)
                        ),
                        Triple(
                            "Material You",
                            stringResource(R.string.theme_material_you),
                            Icons.Default.Android
                        )
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        maxItemsInEachRow = 2,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        themeOptions.forEach { (key, label, icon) ->
                            val isSelected = selectedTheme == key
                            OptionTile(
                                label = label,
                                icon = icon,
                                isSelected = isSelected,
                                onClick = {
                                    viewModel.setSelectedTheme(key)
                                },
                                modifier = Modifier.height(64.dp),
                                maxLines = 1
                            )
                        }
                    }

                    // Tablet Mode Settings
                    if (isTablet) {
                        val tabletTabWidth by viewModel.tabletTabWidth.collectAsStateWithLifecycle()
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.tablet_width_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        ExpressiveSplitButton(
                            items = listOf(400, 500, 600, 700),
                            selectedItem = tabletTabWidth,
                            onItemSelection = { viewModel.setTabletTabWidth(it) },
                            labelProvider = {
                                "${it}dp"
                            },
                            modifier = Modifier.fillMaxWidth(),
                            maxButtonsPerRow = 4
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.sync_ui_to_beat),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        ExpressiveSwitch(
                            checked = uiAmplitudeSyncEnabled,
                            onCheckedChange = { viewModel.setUiAmplitudeSyncEnabled(it) }
                        )
                    }
            }
        }

        // ── Idle Breathing ──────────────────────────────────────────────────
        if (selectedDevice != DeviceProfile.DEVICE_UNKNOWN) {
            ExpandableExpressiveCard(
                title = stringResource(R.string.idle_breathing_title),
                icon = Icons.Default.Air,
                expanded = expandedCardId == "idle",
                onExpandedChange = { expandedCardId = if (it) "idle" else null },
                modifier = Modifier.bringIntoViewRequester(idleBreathingBringIntoViewRequester),
                trailingContent = {
                    ExpressiveSwitch(
                        checked = idleBreathingEnabled,
                        onCheckedChange = onIdleBreathingEnabledChanged
                    )
                }
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = stringResource(R.string.idle_breathing_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )


                    Text(
                        text = stringResource(R.string.idle_pattern),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    val patternOptions = listOf(
                        "static" to stringResource(R.string.idle_pattern_static),
                        "pulse" to stringResource(R.string.idle_pattern_pulse),
                        "wave" to stringResource(R.string.idle_pattern_wave),
                        "rain" to stringResource(R.string.idle_pattern_rain),
                        "zebra" to stringResource(R.string.idle_pattern_zebra),
                        "orbit" to stringResource(R.string.idle_pattern_orbit),
                        "heartbeat" to stringResource(R.string.idle_pattern_heartbeat),
                        "scanner" to stringResource(R.string.idle_pattern_cylon)
                    )

                    ExpressiveSplitButton(
                        items = patternOptions.map { it.first },
                        selectedItem = idlePattern,
                        onItemSelection = onIdlePatternChanged,
                        labelProvider = { key ->
                            patternOptions.find { it.first == key }?.second ?: key
                        },
                        modifier = Modifier.fillMaxWidth(),
                        5
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = stringResource(R.string.idle_pulse_brightness, (idleBrightness * 100).toInt()),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSlider(
                        value = idleBrightness,
                        onValueChange = { viewModel.setIdleBrightness(it) },
                        valueRange = 0.05f..1.0f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.idle_background_brightness, (idleBackgroundBrightness * 100).toInt()),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSlider(
                        value = idleBackgroundBrightness,
                        onValueChange = { viewModel.setIdleBackgroundBrightness(it) },
                        valueRange = 0.0f..0.15f,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = stringResource(R.string.idle_animation_speed, idleAnimationSpeed),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ExpressiveSlider(
                        value = idleAnimationSpeed,
                        onValueChange = { viewModel.setIdleAnimationSpeed(it) },
                        valueRange = 0.5f..2.0f,
                        steps = 14,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = stringResource(R.string.idle_breathing_tile_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val statusBarManager = context.getSystemService(StatusBarManager::class.java)
                                if (statusBarManager != null) {
                                    statusBarManager.requestAddTileService(
                                        ComponentName(context, IdleBreathingTileService::class.java),
                                        context.getString(R.string.idle_breathing_title),
                                        Icon.createWithResource(context, R.drawable.ic_qs_tile_idle),
                                        context.mainExecutor
                                    ) { }
                                }
                            }
                    )
                }
            }
        }

        // ── Developer Mode ──────────────────────────────────────────────────
        AnimatedVisibility(devModeEnabled) {
            ExpandableExpressiveCard(
                title = stringResource(R.string.developer_mode),
                icon = Icons.Default.Code,
                expanded = expandedCardId == "dev",
                onExpandedChange = { expandedCardId = if (it) "dev" else null },
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // 3. Device Spoofing
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                        }

                        Column(
                            modifier = Modifier.padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            val spoofedDevice by viewModel.spoofedDevice.collectAsStateWithLifecycle()
                            val devices = listOf(
                                DeviceProfile.DEVICE_UNKNOWN,
                                DeviceProfile.DEVICE_NP1,
                                DeviceProfile.DEVICE_NP2,
                                DeviceProfile.DEVICE_NP2A,
                                DeviceProfile.DEVICE_NP3A,
                                DeviceProfile.DEVICE_NP3ALITE,
                                DeviceProfile.DEVICE_NP4A,
                                DeviceProfile.DEVICE_NP4B,
                                DeviceProfile.DEVICE_NP4APRO,
                                DeviceProfile.DEVICE_NP3
                            )

                            ExpressiveSplitButton(
                                items = devices,
                                selectedItem = spoofedDevice,
                                onItemSelection = { dev -> viewModel.setSpoofedDevice(dev) },
                                labelProvider = { dev ->
                                    DeviceProfile.shortdeviceName(dev)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                maxButtonsPerRow = 4
                            )
                            BodyText(
                                text = stringResource(R.string.spoof_device_description),
                                size = 11.sp
                            )

                            // Flashlight Spoofing
                            val spoofFlashlightLevels by viewModel.spoofFlashlightLevels.collectAsStateWithLifecycle()
                            Text(
                                text = stringResource(R.string.spoof_flashlight_levels),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val spoofOptions = listOf(null, 1, 5, 20, 100)
                            ExpressiveSplitButton(
                                items = spoofOptions,
                                selectedItem = spoofFlashlightLevels,
                                onItemSelection = { viewModel.setSpoofFlashlightLevels(it) },
                                labelProvider = {
                                    if (it == null) stringResource(R.string.spoof_flashlight_default)
                                    else it.toString()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                maxButtonsPerRow = 5
                            )
                        }
                    }
                }
            }
        }

        // ── Notification Settings (Experimental) ─────────────────────────────
        ExpandableExpressiveCard(
            title = stringResource(R.string.notification_settings),
            subtitle = stringResource(R.string.settings_subtitle_notification_buttons),
            icon = Icons.Default.Notifications,
            expanded = expandedCardId == "notification_settings",
            onExpandedChange = { expandedCardId = if (it) "notification_settings" else null }
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                val notifButton1 by viewModel.notificationButton1.collectAsStateWithLifecycle()
                val notifButton2 by viewModel.notificationButton2.collectAsStateWithLifecycle()
                val notifButton3 by viewModel.notificationButton3.collectAsStateWithLifecycle()
                val actions = listOf("glyphs", "haptics", "torch", "overlay", "broadcast", "none")
                val labelProvider: @Composable (String) -> String = { action ->
                    when (action) {
                        "glyphs" -> stringResource(R.string.notification_action_glyphs)
                        "haptics" -> stringResource(R.string.notification_action_haptics)
                        "torch" -> stringResource(R.string.notification_action_flash)
                        "overlay" -> stringResource(R.string.notification_action_overlay)
                        "broadcast" -> stringResource(R.string.notification_action_broadcast)
                        "none" -> stringResource(R.string.disabled)
                        else -> action
                    }
                }

                Text(
                    text = stringResource(R.string.notification_button_1),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                ExpressiveSplitButton(
                    items = actions,
                    selectedItem = notifButton1,
                    onItemSelection = { viewModel.setNotificationButton1(it) },
                    labelProvider = labelProvider,
                    modifier = Modifier.fillMaxWidth(),
                    maxButtonsPerRow = 4
                )

                Text(
                    text = stringResource(R.string.notification_button_2),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                ExpressiveSplitButton(
                    items = actions,
                    selectedItem = notifButton2,
                    onItemSelection = { viewModel.setNotificationButton2(it) },
                    labelProvider = labelProvider,
                    modifier = Modifier.fillMaxWidth(),
                    maxButtonsPerRow = 4
                )

                Text(
                    text = stringResource(R.string.notification_button_3),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                ExpressiveSplitButton(
                    items = actions,
                    selectedItem = notifButton3,
                    onItemSelection = { viewModel.setNotificationButton3(it) },
                    labelProvider = labelProvider,
                    modifier = Modifier.fillMaxWidth(),
                    maxButtonsPerRow = 4
                )
            }
        }

        ExpandableExpressiveCard(
            title = stringResource(R.string.backup_restore_title),
            subtitle = stringResource(R.string.backup_restore_subtitle),
            icon = Icons.Default.Backup,
            expanded = expandedCardId == "backup_restore",
            onExpandedChange = { expandedCardId = if (it) "backup_restore" else null }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = stringResource(R.string.backup_restore_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                BackupRestoreControls(viewModel = viewModel, includeExport = true)
            }
        }

        // ── Language Selection ──────────────────────────────────────────────
        val currentSpoofLocale by viewModel.spoofLocale.collectAsStateWithLifecycle()
        ExpandableExpressiveCard(
            title = stringResource(R.string.select_language),
            icon = Icons.Default.Language,
            expanded = expandedCardId == "locale",
            onExpandedChange = { expandedCardId = if (it) "locale" else null },
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val locales = listOf(
                    "en" to "🇺🇸 English",
                    "fr" to "🇫🇷 Français",
                    "it" to "🇮🇹 Italiano",
                    "de" to "🇩🇪 Deutsch",
                    "es" to "🇪🇸 Español",
                    "hu" to "🇭🇺 Magyar",
                    "ru" to "🇷🇺 Русский",
                    "sk" to "🇸🇰 Slovenčina",
                    "tr" to "🇹🇷 Türkçe",
                    "pt-BR" to "🇧🇷 Português",
                    "zh-CN" to "🇨🇳 简体中文",
                    "zh-Hant" to "🇹🇼 繁體中文",
                    "ja" to "🇯🇵 日本語",
                    "hi" to "🇮🇳 हिन्दी",
                    "cy" to "🏴󠁧󠁢󠁷󠁬󠁳󠁿 Cymraeg",
                    "ar" to "🇸🇦 العربية",
                    null to "🌐 " + stringResource(R.string.system_language)
                )

                ExpressiveSplitButton(
                    items = locales.map { it.first },
                    selectedItem = currentSpoofLocale,
                    onItemSelection = { tag -> viewModel.setSpoofLocale(tag) },
                    labelProvider = { tag ->
                        locales.firstOrNull { it.first == tag }?.second.orEmpty()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    maxButtonsPerRow = 3
                )
            }
        }



        // ── Links & Info ────────────────────────────────────────────────────

        val uiAmplitude by viewModel.uiAmplitude.collectAsStateWithLifecycle()

        LinkCard(
            title = stringResource(R.string.discord_server),
            icon = ImageVector.vectorResource(id = R.drawable.ic_discord),
            subtitle = stringResource(R.string.discord_long_press_desc),
            isGlowing = !discordClicked,
            uiAmplitude = uiAmplitude,
            onClick = {
                viewModel.markDiscordClicked()
                uriHandler.openUri("https://discord.gg/h7DYNttc8K")
            },
            onLongClick = {
                viewModel.markDiscordClicked()
            }
        )

        LinkCard(
            title = stringResource(R.string.about_title),
            subtitle = stringResource(R.string.version_info, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            icon = Icons.Default.Info,
            onClick = { viewModel.showAbout() }
        )


        Spacer(modifier = Modifier.height(85.dp))
    }
}
