package com.electric.tools.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Speed
import androidx.compose.ui.graphics.Color
import com.electric.tools.model.ToolItem

val electricTools = listOf(
    ToolItem(
        id = "pfi_calculator",
        title = "PFI & Load",
        description = "Power factor ও average load মিটার রিডিং থেকে",
        icon = Icons.Filled.ElectricBolt,
        accentColor = Color(0xFF4FC3F7)   // Blue
    ),
    ToolItem(
        id = "meter_test_bench",
        title = "Meter Test Bench",
        description = "মিটারের accuracy ও error percentage বের করুন",
        icon = Icons.Filled.Speed,
        accentColor = Color(0xFFFFB74D)   // Amber
    ),
    ToolItem(
        id = "pulse_led",
        title = "Instant Load",
        description = "Camera দিয়ে LED blink detect করে instant load মাপুন",
        icon = Icons.Filled.CameraAlt,
        accentColor = Color(0xFF66BB6A)   // Green
    )
    // Add more tools here
)
