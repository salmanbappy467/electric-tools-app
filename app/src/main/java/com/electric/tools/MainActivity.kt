package com.electric.tools

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.electric.tools.model.ToolItem
import com.electric.tools.ui.DashboardScreen
import com.electric.tools.ui.MeterTestBenchScreen
import com.electric.tools.ui.PfiCalculatorScreen
import com.electric.tools.ui.PulseLedScreen
import com.electric.tools.ui.SettingsScreen
import com.electric.tools.ui.ThemeViewModel
import com.electric.tools.ui.theme.ElectricToolsTheme

class MainActivity : ComponentActivity() {

    private val themeViewModel: ThemeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val isDark by themeViewModel.isDarkMode.collectAsState()
            var currentScreen by remember { mutableStateOf("dashboard") }
            var selectedTool by remember { mutableStateOf<ToolItem?>(null) }

            ElectricToolsTheme(darkTheme = isDark, dynamicColor = false) {
                when (currentScreen) {
                    "settings" -> SettingsScreen(
                        isDarkMode = isDark,
                        onThemeToggle = { themeViewModel.toggleTheme(it) },
                        onBack = { currentScreen = "dashboard" }
                    )
                    "tool" -> when (selectedTool?.id) {
                        "pfi_calculator" -> PfiCalculatorScreen(
                            onClose = { currentScreen = "dashboard" }
                        )
                        "meter_test_bench" -> MeterTestBenchScreen(
                            onClose = { currentScreen = "dashboard" }
                        )
                        "pulse_led" -> PulseLedScreen(
                            onBack = { currentScreen = "dashboard" }
                        )
                        else -> DashboardScreen(
                            onSettingsClick = { currentScreen = "settings" },
                            onToolClick = { tool ->
                                selectedTool = tool
                                currentScreen = "tool"
                            }
                        )
                    }
                    else -> DashboardScreen(
                        onSettingsClick = { currentScreen = "settings" },
                        onToolClick = { tool ->
                            selectedTool = tool
                            currentScreen = "tool"
                        }
                    )
                }
            }
        }
    }
}
