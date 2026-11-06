package com.sunmi.tapro.taplink.saf.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import com.sunmi.tapro.taplink.demo.ui.theme.TaplinkTheme

/** Shared SUNMI branding for the running application and Compose previews. */
@Composable
fun SafDemoTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) = TaplinkTheme(darkTheme = darkTheme, content = content)
