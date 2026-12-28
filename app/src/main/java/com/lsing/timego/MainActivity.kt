package com.lsing.timego

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lsing.timego.data.SettingsRepository
import com.lsing.timego.data.ThemeMode
import androidx.lifecycle.lifecycleScope
import com.lsing.timego.ui.TimeGoNavHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.lsing.timego.ui.theme.TimeGoTheme

class MainActivity : ComponentActivity() {
    private val requestedRoute = androidx.compose.runtime.mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        consumeRouteIntent(intent)
        window.decorView.setBackgroundColor(android.graphics.Color.parseColor("#0E0F12"))
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        val settings = SettingsRepository(applicationContext)
        lifecycleScope.launch(Dispatchers.Default) {
            com.lsing.timego.ui.common.prewarmMuscleBodyGeometry()
        }
        setContent {
            // Wait for DataStore asynchronously instead of runBlocking on the main thread, so onCreate
            // finishes immediately and a light-mode user still never sees a dark Surface flash.
            val mode by settings.themeMode.collectAsStateWithLifecycle(initialValue = null)
            val resolvedMode = mode ?: return@setContent
            val darkTheme = when (resolvedMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            DisposableEffect(darkTheme) {
                val transparent = android.graphics.Color.TRANSPARENT
                val barStyle = if (darkTheme) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent)
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                window.decorView.setBackgroundColor(android.graphics.Color.parseColor(if (darkTheme) "#0D1113" else "#F2F0EC"))
                onDispose {}
            }
            TimeGoTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    TimeGoNavHost(
                        requestedRoute = requestedRoute.value,
                        onConsumeRequestedRoute = { requestedRoute.value = null },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        consumeRouteIntent(intent)
    }

    private fun consumeRouteIntent(intent: android.content.Intent?) {
        val route = intent?.getStringExtra(EXTRA_START_ROUTE) ?: return
        if (route in ALLOWED_ROUTES) {
            requestedRoute.value = route
        }
    }

    companion object {
        const val EXTRA_START_ROUTE = "com.lsing.timego.EXTRA_START_ROUTE"
        private val ALLOWED_ROUTES = setOf("log", "routines", "progress")
    }
}
