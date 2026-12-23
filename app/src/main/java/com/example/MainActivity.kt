package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PreferencesRepository
import com.example.data.ThemeMode
import com.example.ui.DaybookApp
import com.example.ui.theme.DaybookTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val prefsRepository = remember { PreferencesRepository(applicationContext) }
            val themeMode by prefsRepository.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val scope = rememberCoroutineScope()

            DaybookTheme(darkTheme = darkTheme) {
                DaybookApp(
                    themeMode = themeMode,
                    isDarkTheme = darkTheme,
                    onSelectTheme = { mode ->
                        scope.launch { prefsRepository.setThemeMode(mode) }
                    }
                )
            }
        }
    }
}
