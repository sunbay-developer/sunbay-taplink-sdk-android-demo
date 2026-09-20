package com.sunmi.tapro.taplink.saf.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.sunmi.tapro.taplink.saf.ui.theme.SafDemoTheme

/**
 * Single-activity entry point for the standalone SAF demo.
 */
class SafMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SafDemoTheme {
                SafNavGraph()
            }
        }
    }
}
