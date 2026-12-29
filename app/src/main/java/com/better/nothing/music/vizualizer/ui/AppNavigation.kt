package com.better.nothing.music.vizualizer.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.better.nothing.music.vizualizer.ui.SecondaryScreens.AboutScreen
import com.better.nothing.music.vizualizer.ui.SecondaryScreens.AppBlacklistScreen
import com.better.nothing.music.vizualizer.ui.SecondaryScreens.IdleBreathingSettingsScreen
import com.better.nothing.music.vizualizer.ui.SecondaryScreens.LicenseScreen
import com.better.nothing.music.vizualizer.ui.SecondaryScreens.ProjectMSettingsScreen
import com.better.nothing.music.vizualizer.ui.SecondaryScreens.StatsScreen
import com.better.nothing.music.vizualizer.ui.SecondaryScreens.WelcomeTourScreen

internal object AppNavigationRoutes {
    const val HOME = "home"
    const val ABOUT = "about"
    const val LICENSE = "license"
    const val STATS = "stats"
    const val APP_BLACKLIST = "app_blacklist"
    const val IDLE_BREATHING_SETTINGS = "idle_breathing_settings"
    const val PROJECTM_SETTINGS = "projectm_settings"
    const val WELCOME_TOUR = "welcome_tour"
}

internal data class NavigationRequest(
    val id: Int,
    val route: String
)

@Composable
internal fun MainNavigationHost(
    navController: NavHostController,
    viewModel: MainViewModel,
    isTablet: Boolean
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    LaunchedEffect(currentRoute) {
        viewModel.setStatsScreenVisible(currentRoute == AppNavigationRoutes.STATS)
    }

    NavHost(
        navController = navController,
        startDestination = AppNavigationRoutes.HOME,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { it },
                animationSpec = tween(400, easing = EaseOutCubic)
            ) + scaleIn(
                initialScale = 0.94f,
                transformOrigin = TransformOrigin(0f, 0.5f),
                animationSpec = tween(400, easing = EaseOutCubic)
            ) + fadeIn(animationSpec = tween(400, easing = EaseOutCubic))
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { -it / 4 },
                animationSpec = tween(350, easing = EaseOutCubic)
            ) + scaleOut(
                targetScale = 0.92f,
                transformOrigin = TransformOrigin(0f, 0.5f),
                animationSpec = tween(350, easing = EaseOutCubic)
            ) + fadeOut(animationSpec = tween(350, easing = EaseOutCubic))
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -it / 5 },
                animationSpec = tween(400, easing = EaseOutCubic)
            ) + scaleIn(
                initialScale = 0.92f,
                transformOrigin = TransformOrigin(0f, 0.5f),
                animationSpec = tween(400, easing = EaseOutCubic)
            ) + fadeIn(animationSpec = tween(400, easing = EaseOutCubic))
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { it },
                animationSpec = tween(400, easing = EaseOutCubic)
            ) + scaleOut(
                targetScale = 0.88f,
                transformOrigin = TransformOrigin(0f, 0.5f),
                animationSpec = tween(400, easing = EaseOutCubic)
            ) + fadeOut(animationSpec = tween(400, easing = EaseOutCubic))
        }
    ) {
        composable(AppNavigationRoutes.HOME) {}

        composable(AppNavigationRoutes.ABOUT) {
            SecondaryDestinationFrame(
                isTablet = isTablet,
                navController = navController,
                onDismiss = { navController.popBackStack() }
            ) {
                AboutScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenLicense = {
                        navController.navigate(AppNavigationRoutes.LICENSE) {
                            launchSingleTop = true
                        }
                    },
                    onOpenWelcomeTour = {
                        navController.navigate(AppNavigationRoutes.WELCOME_TOUR) {
                            popUpTo(AppNavigationRoutes.ABOUT) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                )
            }
        }

        composable(AppNavigationRoutes.LICENSE) {
            SecondaryDestinationFrame(
                isTablet = isTablet,
                navController = navController,
                onDismiss = { navController.popBackStack() }
            ) {
                LaunchedEffect(viewModel) {
                    viewModel.ensureLicenseLoaded()
                }
                LicenseScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(AppNavigationRoutes.STATS) {
            SecondaryDestinationFrame(
                isTablet = isTablet,
                navController = navController,
                onDismiss = { navController.popBackStack() }
            ) {
                StatsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(AppNavigationRoutes.APP_BLACKLIST) {
            SecondaryDestinationFrame(
                isTablet = isTablet,
                navController = navController,
                onDismiss = { navController.popBackStack() }
            ) {
                AppBlacklistScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(AppNavigationRoutes.IDLE_BREATHING_SETTINGS) {
            SecondaryDestinationFrame(
                isTablet = isTablet,
                navController = navController,
                onDismiss = { navController.popBackStack() }
            ) {
                IdleBreathingSettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }

        composable(AppNavigationRoutes.PROJECTM_SETTINGS) {
            SecondaryDestinationFrame(
                isTablet = isTablet,
                navController = navController,
                onDismiss = { navController.popBackStack() }
            ) {
                ProjectMSettingsScreen(onBack = { navController.popBackStack() })
            }
        }

        composable(AppNavigationRoutes.WELCOME_TOUR) {
            SecondaryDestinationFrame(
                isTablet = isTablet,
                navController = navController,
                onDismiss = {},
                dismissOnBackdropTap = false,
                allowBack = false
            ) {
                val isFirstTime by viewModel.isFirstTime.collectAsStateWithLifecycle()
                WelcomeTourScreen(
                    viewModel = viewModel,
                    onDismiss = {
                        if (isFirstTime) {
                            viewModel.dismissFirstTime()
                        }
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}

@Composable
private fun SecondaryDestinationFrame(
    isTablet: Boolean,
    navController: NavHostController,
    onDismiss: () -> Unit,
    dismissOnBackdropTap: Boolean = true,
    allowBack: Boolean = true,
    content: @Composable () -> Unit
) {
    var backProgress by remember { mutableStateOf(0f) }
    var touchPivotX by remember { mutableStateOf(0.5f) }
    var touchPivotY by remember { mutableStateOf(0.5f) }
    var boxHeight by remember { mutableStateOf(1f) }

    PredictiveBackHandler(enabled = true) { progress ->
        if (!allowBack) {
            try {
                progress.collect { }
            } catch (_: Exception) {
            }
            return@PredictiveBackHandler
        }
        if (!isTablet) {
            try {
                progress.collect { backEvent ->
                    backProgress = backEvent.progress
                    touchPivotX = if (backEvent.swipeEdge == androidx.activity.BackEventCompat.EDGE_LEFT) 0f else 1f
                    touchPivotY = if (boxHeight > 0f) (backEvent.touchY / boxHeight).coerceIn(0f, 1f) else 0.5f
                }
                onDismiss()
                animate(
                    initialValue = backProgress,
                    targetValue = 1f,
                    animationSpec = tween(200, easing = EaseOutCubic)
                ) { value, _ ->
                    backProgress = value
                }
            } catch (_: Exception) {
                animate(
                    initialValue = backProgress,
                    targetValue = 0f,
                    animationSpec = tween(250, easing = EaseOutCubic)
                ) { value, _ ->
                    backProgress = value
                }
            } finally {
                backProgress = 0f
            }
        } else {
            try {
                progress.collect { }
                onDismiss()
            } catch (_: Exception) {
            }
        }
    }

    if (!isTablet) {
        val cornerRadius = 32.dp * backProgress
        val elevation = 16.dp * backProgress
        val scale = 1f - 0.12f * backProgress
        val alpha = 1f - 0.15f * backProgress

        Box(
            modifier = Modifier
                .fillMaxSize()
                .onSizeChanged { boxHeight = it.height.toFloat() }
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(touchPivotX, touchPivotY)
                        this.alpha = alpha
                    }
                    .clip(RoundedCornerShape(cornerRadius)),
                shape = RoundedCornerShape(cornerRadius),
                color = MaterialTheme.colorScheme.background,
                shadowElevation = elevation
            ) {
                Box(Modifier.fillMaxSize()) {
                    content()
                }
            }
        }
        return
    }

    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (dismissOnBackdropTap) {
                        onDismiss()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.94f)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
            shadowElevation = 24.dp,
        ) {
            Box(Modifier.fillMaxSize()) {
                content()
            }
        }
    }
}
