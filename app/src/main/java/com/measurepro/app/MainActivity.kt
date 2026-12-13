package com.measurepro.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.measurepro.app.ui.AppRoot
import com.measurepro.app.ui.theme.MeasureProTheme
import com.measurepro.app.viewmodel.HistoryViewModel
import com.measurepro.app.viewmodel.SettingsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsVm: SettingsViewModel = viewModel()
            val historyVm: HistoryViewModel = viewModel()
            val settings by settingsVm.settings.collectAsState()
            MeasureProTheme(settings.theme) { AppRoot(settingsVm, historyVm) }
        }
    }
}
