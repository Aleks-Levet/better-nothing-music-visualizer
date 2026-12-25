package com.better.nothing.music.vizualizer.ui.SecondaryScreens

import android.content.Intent
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.projectm.ProjectMSettings
import com.better.nothing.music.vizualizer.ui.BodyText
import com.better.nothing.music.vizualizer.ui.CardHeader
import com.better.nothing.music.vizualizer.ui.ExpressiveCard
import com.better.nothing.music.vizualizer.ui.ExpressiveSlider
import com.better.nothing.music.vizualizer.ui.ExpressiveSwitch
import com.better.nothing.music.vizualizer.ui.ExpressiveSplitButton
import com.better.nothing.music.vizualizer.ui.ExpandableExpressiveCard
import com.better.nothing.music.vizualizer.ui.LocalAppSpacing
import com.better.nothing.music.vizualizer.ui.ScreenTitle
import com.better.nothing.music.vizualizer.ui.secondaryScreenTopInset
import kotlin.math.roundToInt

@Composable
internal fun ProjectMSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember(context) { ProjectMSettings(context) }
    var maxScreenBrightness by rememberSaveable { mutableStateOf(settings.maxScreenBrightness) }
    var keepScreenOn by rememberSaveable { mutableStateOf(settings.keepScreenOn) }
    var shakeToSwitchPresets by rememberSaveable { mutableStateOf(settings.shakeToSwitchPresets) }
    var syncPresetsOverUdp by rememberSaveable { mutableStateOf(settings.syncPresetsOverUdp) }
    var autoSwitchPresets by rememberSaveable { mutableStateOf(settings.autoSwitchPresets) }
    var autoSwitchDurationSeconds by rememberSaveable {
        mutableIntStateOf(settings.autoSwitchDurationSeconds)
    }
    var autoSwitchExpanded by rememberSaveable { mutableStateOf(false) }
    var qualityExpanded by rememberSaveable { mutableStateOf(false) }
    var presetFilterExpanded by rememberSaveable { mutableStateOf(false) }
    var presetFilter by rememberSaveable { mutableStateOf(settings.presetFilter) }
    var renderResolution by rememberSaveable { mutableStateOf(settings.renderResolution) }
    val presetManager = remember(context) { com.better.nothing.music.vizualizer.projectm.ProjectMPresetManager(context) }
    var disabledCategories by remember { mutableStateOf(settings.disabledCategories) }
    val categories = remember(presetManager) { presetManager.getAllCategories() }
    var favoritePresets by remember {
        mutableStateOf(presetManager.getAvailablePresets().filter { presetManager.isFavorite(it) })
    }
    var favoritesExpanded by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .secondaryScreenTopInset()
                    .padding(horizontal = LocalAppSpacing.current.edge)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                    ScreenTitle(
                        text = stringResource(R.string.milkdrop_visualizer_settings),
                        modifier = Modifier.weight(1f),
                    )
                }

                ExpressiveCard(modifier = Modifier.fillMaxWidth()) {
                    CardHeader(
                        title = stringResource(R.string.milkdrop_max_brightness),
                        trailingContent = {
                            ExpressiveSwitch(
                                checked = maxScreenBrightness,
                                onCheckedChange = {
                                    maxScreenBrightness = it
                                    settings.setMaxScreenBrightness(it)
                                },
                            )
                        },
                    )
                    BodyText(stringResource(R.string.milkdrop_max_brightness_desc))
                }

                ExpressiveCard(modifier = Modifier.fillMaxWidth()) {
                    CardHeader(
                        title = stringResource(R.string.milkdrop_keep_screen_on),
                        trailingContent = {
                            ExpressiveSwitch(
                                checked = keepScreenOn,
                                onCheckedChange = {
                                    keepScreenOn = it
                                    settings.setKeepScreenOn(it)
                                },
                            )
                        },
                    )
                    BodyText(stringResource(R.string.milkdrop_keep_screen_on_desc))
                }

                ExpressiveCard(modifier = Modifier.fillMaxWidth()) {
                    CardHeader(
                        title = "Shake to switch presets",
                        trailingContent = {
                            ExpressiveSwitch(
                                checked = shakeToSwitchPresets,
                                onCheckedChange = {
                                    shakeToSwitchPresets = it
                                    settings.setShakeToSwitchPresets(it)
                                },
                            )
                        },
                    )
                    BodyText("Switch to a random preset when shaking the device.")
                }

                ExpressiveCard(modifier = Modifier.fillMaxWidth()) {
                    CardHeader(
                        title = stringResource(R.string.milkdrop_sync_presets_udp),
                        trailingContent = {
                            ExpressiveSwitch(
                                checked = syncPresetsOverUdp,
                                onCheckedChange = {
                                    syncPresetsOverUdp = it
                                    settings.setSyncPresetsOverUdp(it)
                                },
                            )
                        },
                    )
                    BodyText(stringResource(R.string.milkdrop_sync_presets_udp_desc))
                }

                ExpandableExpressiveCard(
                    title = stringResource(R.string.milkdrop_auto_switch),
                    subtitle = stringResource(R.string.milkdrop_auto_switch_desc),
                    icon = Icons.Default.Timer,
                    expanded = autoSwitchExpanded,
                    onExpandedChange = { autoSwitchExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                    trailingContent = {
                        ExpressiveSwitch(
                            checked = autoSwitchPresets,
                            onCheckedChange = {
                                autoSwitchPresets = it
                                settings.setAutoSwitchPresets(it)
                            },
                        )
                    },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val durationIndex = ProjectMSettings.AUTO_SWITCH_DURATIONS
                            .indexOf(autoSwitchDurationSeconds)
                            .coerceAtLeast(0)
                        CardHeader(
                            title = stringResource(R.string.milkdrop_switch_interval),
                            trailingContent = {
                                Text(
                                    text = stringResource(R.string.milkdrop_seconds_format, autoSwitchDurationSeconds),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            },
                        )
                        ExpressiveSlider(
                            value = durationIndex.toFloat(),
                            onValueChange = { value ->
                                val index = value.roundToInt()
                                    .coerceIn(ProjectMSettings.AUTO_SWITCH_DURATIONS.indices)
                                val seconds = ProjectMSettings.AUTO_SWITCH_DURATIONS[index]
                                if (seconds != autoSwitchDurationSeconds) {
                                    autoSwitchDurationSeconds = seconds
                                    settings.setAutoSwitchDurationSeconds(seconds)
                                }
                            },
                            valueRange = 0f..(ProjectMSettings.AUTO_SWITCH_DURATIONS.lastIndex.toFloat()),
                            steps = ProjectMSettings.AUTO_SWITCH_DURATIONS.size - 2,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(R.string.milkdrop_5_seconds), style = MaterialTheme.typography.labelSmall)
                            Text(stringResource(R.string.milkdrop_100_seconds), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                ExpandableExpressiveCard(
                    title = stringResource(R.string.milkdrop_filter_presets),
                    subtitle = stringResource(R.string.milkdrop_filter_presets_desc),
                    icon = Icons.Default.Tune,
                    expanded = presetFilterExpanded,
                    onExpandedChange = { presetFilterExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ExpressiveSplitButton(
                            items = ProjectMSettings.PresetFilter.entries,
                            selectedItem = presetFilter,
                            onItemSelection = { filter ->
                                presetFilter = filter
                                settings.setPresetFilter(filter)
                            },
                            labelProvider = { filter ->
                                stringResource(
                                    when (filter) {
                                        ProjectMSettings.PresetFilter.FAVORITES_ONLY ->
                                            R.string.milkdrop_filter_favorites_only
                                        ProjectMSettings.PresetFilter.BNMV_OPTIMIZED ->
                                            R.string.milkdrop_filter_bnmv_optimized
                                        ProjectMSettings.PresetFilter.ALL_PRESETS ->
                                            R.string.milkdrop_filter_all_presets
                                    }
                                )
                            },
                        )

                        if (presetFilter == ProjectMSettings.PresetFilter.ALL_PRESETS) {
                            Spacer(Modifier.height(4.dp))
                            CardHeader(
                                title = stringResource(R.string.milkdrop_categories),
                            )
                            BodyText(stringResource(R.string.milkdrop_categories_desc))

                            Column(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                categories.forEach { category ->
                                    val isEnabled = category !in disabledCategories
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = category,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        ExpressiveSwitch(
                                            checked = isEnabled,
                                            onCheckedChange = { checked ->
                                                settings.setCategoryEnabled(category, checked)
                                                disabledCategories = settings.disabledCategories
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                ExpandableExpressiveCard(
                    title = stringResource(R.string.milkdrop_favorite_presets_title),
                    subtitle = stringResource(R.string.milkdrop_favorite_presets_subtitle),
                    icon = Icons.Default.Favorite,
                    expanded = favoritesExpanded,
                    onExpandedChange = { favoritesExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                    trailingContent = {
                        Text(
                            text = favoritePresets.size.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (favoritePresets.isEmpty()) {
                            BodyText(stringResource(R.string.milkdrop_no_favorite_presets))
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        try {
                                            val jsonObject = JSONObject().apply {
                                                put("favorite_milkdrop_presets", JSONArray(presetManager.getFavoritePresetPathsForExport()))
                                                put("presets", JSONArray().apply {
                                                    favoritePresets.forEach { file ->
                                                        put(JSONObject().apply {
                                                            put("name", file.name)
                                                            put("category", presetManager.getCategoryForPreset(file))
                                                            put("path", presetManager.presetsDir.canonicalFile.toPath().relativize(file.canonicalFile.toPath()).toString())
                                                        })
                                                    }
                                                })
                                            }
                                            val jsonString = jsonObject.toString(2)
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "application/json"
                                                putExtra(Intent.EXTRA_SUBJECT, "BNMV Favorite MilkDrop Presets")
                                                putExtra(Intent.EXTRA_TEXT, jsonString)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Share Favorite Presets JSON"))
                                        } catch (e: Exception) {
                                            android.widget.Toast.makeText(context, "Failed to share JSON", android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.milkdrop_share_json_button))
                                }
                            }

                            Spacer(Modifier.height(4.dp))
                            CardHeader(title = "Favorites List (${favoritePresets.size})")

                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                favoritePresets.forEach { presetFile ->
                                    val category = presetManager.getCategoryForPreset(presetFile)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = presetFile.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = category,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                presetManager.toggleFavorite(presetFile)
                                                favoritePresets = presetManager.getAvailablePresets().filter { presetManager.isFavorite(it) }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Remove from favorites",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ExpandableExpressiveCard(
                    title = stringResource(R.string.milkdrop_visualizer_quality),
                    subtitle = stringResource(R.string.milkdrop_visualizer_quality_desc),
                    icon = Icons.Default.Tune,
                    expanded = qualityExpanded,
                    onExpandedChange = { qualityExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardHeader(title = stringResource(R.string.milkdrop_render_resolution))
                        ExpressiveSplitButton(
                            items = ProjectMSettings.RenderResolution.entries,
                            selectedItem = renderResolution,
                            onItemSelection = { resolution ->
                                renderResolution = resolution
                                settings.setRenderResolution(resolution)
                            },
                            labelProvider = { resolution ->
                                stringResource(
                                    when (resolution) {
                                        ProjectMSettings.RenderResolution.FULL -> R.string.milkdrop_resolution_full
                                        ProjectMSettings.RenderResolution.HALF -> R.string.milkdrop_resolution_half
                                        ProjectMSettings.RenderResolution.QUARTER -> R.string.milkdrop_resolution_quarter
                                        ProjectMSettings.RenderResolution.ONE_EIGHTH -> R.string.milkdrop_resolution_one_eighth
                                    }
                                )
                            },
                            maxButtonsPerRow = 2,
                        )
                    }
                }

                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}
