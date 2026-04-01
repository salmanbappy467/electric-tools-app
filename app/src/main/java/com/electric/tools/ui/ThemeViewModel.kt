package com.electric.tools.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.electric.tools.data.ThemePreference
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ThemeViewModel(app: Application) : AndroidViewModel(app) {

    val isDarkMode = ThemePreference.isDarkMode(app)
        .stateIn(viewModelScope, SharingStarted.Eagerly, true) // default: dark

    fun toggleTheme(isDark: Boolean) {
        viewModelScope.launch {
            ThemePreference.setDarkMode(getApplication(), isDark)
        }
    }
}
