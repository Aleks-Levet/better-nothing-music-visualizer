package com.better.nothing.music.vizualizer.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration

@Composable
internal fun Modifier.screenTopInset(): Modifier =
    windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))

@Composable
internal fun Modifier.secondaryScreenTopInset(): Modifier =
    if (LocalConfiguration.current.smallestScreenWidthDp < 600) {
        screenTopInset()
    } else {
        this
    }
