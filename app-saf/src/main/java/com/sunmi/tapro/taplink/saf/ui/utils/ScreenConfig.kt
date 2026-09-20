package com.sunmi.tapro.taplink.saf.ui.utils

import android.app.Activity
import android.content.res.Configuration
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowHeightSizeClass
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

enum class ScreenOrientation { Portrait, Landscape }

enum class ScreenSize { Compact, Medium, Expanded }

/** Combined screen configuration for adaptive layouts. */
data class ScreenConfig(
    val orientation: ScreenOrientation,
    val widthSize: ScreenSize,
    val heightSize: ScreenSize
) {
    val isLandscape: Boolean get() = orientation == ScreenOrientation.Landscape
}

private fun mapToScreenSize(widthSizeClass: WindowWidthSizeClass): ScreenSize = when (widthSizeClass) {
    WindowWidthSizeClass.Compact -> ScreenSize.Compact
    WindowWidthSizeClass.Medium -> ScreenSize.Medium
    WindowWidthSizeClass.Expanded -> ScreenSize.Expanded
    else -> ScreenSize.Compact
}

private fun mapToScreenSize(heightSizeClass: WindowHeightSizeClass): ScreenSize = when (heightSizeClass) {
    WindowHeightSizeClass.Compact -> ScreenSize.Compact
    WindowHeightSizeClass.Medium -> ScreenSize.Medium
    WindowHeightSizeClass.Expanded -> ScreenSize.Expanded
    else -> ScreenSize.Compact
}

@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
fun rememberScreenConfig(): ScreenConfig {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    val activity = context as? Activity
    val windowSizeClass: WindowSizeClass? = if (activity != null) {
        calculateWindowSizeClass(activity)
    } else {
        null
    }

    return remember(
        configuration.orientation,
        configuration.screenWidthDp,
        configuration.screenHeightDp,
        windowSizeClass
    ) {
        val orientation = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
            ScreenOrientation.Landscape
        } else {
            ScreenOrientation.Portrait
        }
        val widthSize = windowSizeClass?.let { mapToScreenSize(it.widthSizeClass) } ?: ScreenSize.Compact
        val heightSize = windowSizeClass?.let { mapToScreenSize(it.heightSizeClass) } ?: ScreenSize.Compact
        ScreenConfig(orientation, widthSize, heightSize)
    }
}
