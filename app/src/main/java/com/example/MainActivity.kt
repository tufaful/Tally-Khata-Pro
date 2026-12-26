package com.example

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AppThemeMode
import com.example.ui.MainViewModel
import com.example.ui.MainViewModelFactory
import com.example.ui.navigation.TallyApp
import com.example.ui.theme.TallyKhataTheme

class MainActivity : FragmentActivity() {

    private val mainViewModel: MainViewModel by viewModels {
        MainViewModelFactory(application)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleNotificationIntent(intent)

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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val customerId = intent?.getLongExtra("navigate_customer_id", -1L) ?: -1L
        if (customerId > 0L) {
            mainViewModel.setPendingCustomerNavigation(customerId)
            intent?.removeExtra("navigate_customer_id")
        }
    }

    override fun onResume() {
        super.onResume()
        mainViewModel.clearAutoLockSuppression()
    }

    override fun onStop() {
        super.onStop()
        // Automatically re-lock when moving to background (ignore configuration changes like rotation)
        if (!isChangingConfigurations) {
            mainViewModel.lockApp()
        }
    }
}
