package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AppThemeMode
import com.example.ui.MainViewModel
import com.example.ui.MainViewModelFactory
import com.example.ui.navigation.TallyApp
import com.example.ui.theme.TallyKhataTheme

class MainActivity : ComponentActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModelFactory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by mainViewModel.themeMode.collectAsStateWithLifecycle()
            val pinEnabled by mainViewModel.pinEnabled.collectAsStateWithLifecycle()
            val privacyMode by mainViewModel.privacyMode.collectAsStateWithLifecycle()

            // Protect sensitive financial data from screenshots and Recents preview leakage
            LaunchedEffect(pinEnabled, privacyMode) {
                if (pinEnabled || privacyMode) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            val isDark = when (themeMode) {
                AppThemeMode.DARK -> true
                AppThemeMode.LIGHT -> false
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            TallyKhataTheme(darkTheme = isDark) {
                TallyApp(viewModel = mainViewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Automatically re-lock when moving to background (ignore configuration changes like rotation)
        if (!isChangingConfigurations) {
            mainViewModel.lockApp()
        }
    }
}
