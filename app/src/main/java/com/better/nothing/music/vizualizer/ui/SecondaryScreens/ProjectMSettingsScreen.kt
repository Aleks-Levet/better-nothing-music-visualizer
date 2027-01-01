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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.projectm.ProjectMSettings
import com.better.nothing.music.vizualizer.ui.BodyText
import com.better.nothing.music.vizualizer.ui.CardHeader
import com.better.nothing.music.vizualizer.ui.ExpressiveSlider
import com.better.nothing.music.vizualizer.ui.ExpressiveSwitch
import com.better.nothing.music.vizualizer.ui.FuckingSwitchCard
import com.better.nothing.music.vizualizer.ui.ExpressiveSplitButton
import com.better.nothing.music.vizualizer.ui.ExpandableExpressiveCard
import com.better.nothing.music.vizualizer.ui.LocalAppSpacing
import com.better.nothing.music.vizualizer.ui.ScreenTitle
import com.better.nothing.music.vizualizer.ui.secondaryScreenTopInset
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun ProjectMSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember(context) { ProjectMSettings(context) }
    var maxScreenBrightness by rememberSaveable { mutableStateOf(settings.maxScreenBrightness) }
    var releaseBrightnessWhenSilent by rememberSaveable { mutableStateOf(settings.releaseBrightnessWhenSilent) }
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
    var renderFrameRate by rememberSaveable { mutableStateOf(settings.renderFrameRate) }
    val presetManager = remember(context) { com.better.nothing.music.vizualizer.projectm.ProjectMPresetManager(context) }
    var disabledCategories by remember { mutableStateOf(settings.disabledCategories) }
    var categories by remember { mutableStateOf<List<String>>(emptyList()) }
    var favoritePresets by remember { mutableStateOf<List<File>>(emptyList()) }

    LaunchedEffect(presetManager) {
        withContext(Dispatchers.IO) {
            val cats = presetManager.getAllCategories()
            val favs = presetManager.getAvailablePresets().filter { presetManager.isFavorite(it) }
            withContext(Dispatchers.Main) {
                categories = cats
                favoritePresets = favs
            }
        }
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
                    .padding(horizontal = LocalAppSpacing.current.edge)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Spacer(modifier = Modifier.secondaryScreenTopInset())
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.offset(x = (-12).dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                    ScreenTitle(
                        text = stringResource(R.string.milkdrop_visualizer_settings),
                        modifier = Modifier.padding(bottom = 0.dp),
                    )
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
                        CardHeader(title = stringResource(R.string.milkdrop_render_frame_rate))
                        ExpressiveSplitButton(
                            items = ProjectMSettings.RenderFrameRate.entries,
                            selectedItem = renderFrameRate,
                            onItemSelection = { frameRate ->
                                renderFrameRate = frameRate
                                settings.setRenderFrameRate(frameRate)
                            },
                            labelProvider = { frameRate ->
                                frameRate.fps?.toString()
                                    ?: stringResource(R.string.milkdrop_frame_rate_auto)
                            },
                            maxButtonsPerRow = 3,
                        )
                    }
                }

                FuckingSwitchCard(
                    title = stringResource(R.string.milkdrop_max_brightness),
                    subtitle = stringResource(R.string.milkdrop_max_brightness_desc),
                    icon = Icons.Default.Brightness7,
                    checked = maxScreenBrightness,
                    onCheckedChange = {
                        maxScreenBrightness = it
                        settings.setMaxScreenBrightness(it)
                    }
                )

                FuckingSwitchCard(
                    title = stringResource(R.string.milkdrop_release_when_silent),
                    subtitle = stringResource(R.string.milkdrop_release_when_silent_desc),
                    icon = Icons.Default.BrightnessLow,
                    checked = releaseBrightnessWhenSilent,
                    enabled = maxScreenBrightness,
                    onCheckedChange = {
                        releaseBrightnessWhenSilent = it
                        settings.setReleaseBrightnessWhenSilent(it)
                    }
                )

                FuckingSwitchCard(
                    title = stringResource(R.string.milkdrop_keep_screen_on),
                    subtitle = stringResource(R.string.milkdrop_keep_screen_on_desc),
                    icon = Icons.Default.Smartphone,
                    checked = keepScreenOn,
                    onCheckedChange = {
                        keepScreenOn = it
                        settings.setKeepScreenOn(it)
                    }
                )

                FuckingSwitchCard(
                    title = stringResource(R.string.milkdrop_shake_to_switch),
                    subtitle = stringResource(R.string.milkdrop_shake_to_switch_desc),
                    icon = Icons.Default.Shuffle,
                    checked = shakeToSwitchPresets,
                    onCheckedChange = {
                        shakeToSwitchPresets = it
                        settings.setShakeToSwitchPresets(it)
                    }
                )

                FuckingSwitchCard(
                    title = stringResource(R.string.milkdrop_sync_presets_udp),
                    subtitle = stringResource(R.string.milkdrop_sync_presets_udp_desc),
                    icon = Icons.Default.Sync,
                    checked = syncPresetsOverUdp,
                    onCheckedChange = {
                        syncPresetsOverUdp = it
                        settings.setSyncPresetsOverUdp(it)
                    }
                )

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
                                            text = presetManager.getCategoryLabel(category),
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
                            CardHeader(
                                title = stringResource(R.string.milkdrop_favorites_count, favoritePresets.size),
                                trailingContent = {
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
                                                    putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.milkdrop_share_subject))
                                                    putExtra(Intent.EXTRA_TEXT, jsonString)
                                                }
                                                context.startActivity(Intent.createChooser(sendIntent, context.getString(R.string.milkdrop_share_title)))
                                            } catch (e: Exception) {
                                                android.widget.Toast.makeText(context, R.string.milkdrop_share_failed, android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.secondary,
                                            contentColor = MaterialTheme.colorScheme.onSecondary
                                        )
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.milkdrop_share_json_button))
                                    }
                                }
                            )

                            @OptIn(ExperimentalMaterial3Api::class)
                            val carouselState = rememberCarouselState(itemCount = { favoritePresets.size })

                            @OptIn(ExperimentalMaterial3Api::class)
                            HorizontalMultiBrowseCarousel(
                                state = carouselState,
                                preferredItemWidth = 160.dp,
                                itemSpacing = 8.dp,
                                contentPadding = PaddingValues(horizontal = 4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp),
                            ) { index ->
                                val presetFile = favoritePresets.getOrNull(index) ?: return@HorizontalMultiBrowseCarousel
                                val category = remember(presetFile) { presetManager.getCategoryForPreset(presetFile) }
                                val thumbnailFile = remember(presetFile) { presetManager.getThumbnailFile(presetFile) }
                                val hasThumbnail = remember(thumbnailFile) { thumbnailFile.exists() }

                                Surface(
                                    modifier = Modifier
                                        .size(160.dp)
                                        .maskClip(MaterialTheme.shapes.medium),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    tonalElevation = 2.dp,
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        if (hasThumbnail) {
                                            AsyncImage(
                                                model = thumbnailFile,
                                                contentDescription = presetFile.nameWithoutExtension,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Star,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.size(36.dp),
                                                )
                                            }
                                        }

                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .align(Alignment.BottomCenter)
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(
                                                            Color.Transparent,
                                                            Color.Black.copy(alpha = 0.85f),
                                                        )
                                                    )
                                                )
                                                .padding(horizontal = 8.dp, vertical = 6.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = presetFile.nameWithoutExtension,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = presetManager.getCategoryLabel(category),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White.copy(alpha = 0.8f),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        presetManager.toggleFavorite(presetFile)
                                                        favoritePresets = presetManager.getAvailablePresets().filter { presetManager.isFavorite(it) }
                                                    },
                                                    modifier = Modifier.size(28.dp),
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = stringResource(R.string.milkdrop_remove_favorite),
                                                        tint = Color.White.copy(alpha = 0.9f),
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}
