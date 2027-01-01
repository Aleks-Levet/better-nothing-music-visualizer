package com.better.nothing.music.vizualizer.ui.SecondaryScreens

import android.annotation.SuppressLint
import android.app.StatusBarManager
import android.content.ComponentName
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.better.nothing.music.vizualizer.R
import com.better.nothing.music.vizualizer.service.IdleBreathingTileService
import com.better.nothing.music.vizualizer.ui.*

@SuppressLint("NewApi")
@Composable
internal fun IdleBreathingSettingsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val tileTitle = stringResource(R.string.idle_breathing_title)
    val idleBreathingEnabled by viewModel.idleBreathingEnabled.collectAsStateWithLifecycle()
    val idlePattern by viewModel.idlePattern.collectAsStateWithLifecycle()
    val idleBrightness by viewModel.idleBrightness.collectAsStateWithLifecycle()
    val idleBackgroundBrightness by viewModel.idleBackgroundBrightness.collectAsStateWithLifecycle()
    val idleAnimationSpeed by viewModel.idleAnimationSpeed.collectAsStateWithLifecycle()
    val isIdleBreathingOnlyModeActive by viewModel.isIdleBreathingOnlyModeActive.collectAsStateWithLifecycle()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(modifier = Modifier.secondaryScreenTopInset())
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.offset(x = (-12).dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
                ScreenTitle(
                    text = tileTitle,
                    modifier = Modifier.padding(bottom = 0.dp)
                )
            }

            if (isIdleBreathingOnlyModeActive) {
                ExpressiveCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_qs_tile_idle),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = stringResource(R.string.idle_breathing_only_mode_active),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(
                            onClick = { viewModel.stopIdleBreathingOnlyMode() },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.idle_breathing_action_stop),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            FuckingHeaderSwitch(
                title = tileTitle,
                checked = idleBreathingEnabled,
                onCheckedChange = { viewModel.setIdleBreathingEnabled(it) }
            )

            Text(
                text = stringResource(R.string.idle_breathing_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = 4.dp)
            )

            Text(
                text = stringResource(R.string.idle_breathing_tile_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .clickable(enabled = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val statusBarManager = context.getSystemService(StatusBarManager::class.java)
                        if (statusBarManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            statusBarManager.requestAddTileService(
                                ComponentName(context, IdleBreathingTileService::class.java),
                                tileTitle,
                                Icon.createWithResource(context, R.drawable.ic_qs_tile_idle),
                                ContextCompat.getMainExecutor(context)
                            ) { }
                        }
                    }
            )

            ExpressiveCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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
                        onItemSelection = { viewModel.setIdlePattern(it) },
                        labelProvider = { key ->
                            patternOptions.find { it.first == key }?.second ?: key
                        },
                        modifier = Modifier.fillMaxWidth(),
                        maxButtonsPerRow = 3
                    )
                }
            }

            ExpressiveCard(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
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


                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}
