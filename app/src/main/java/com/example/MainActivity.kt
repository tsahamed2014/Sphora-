package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.ThemePreferences
import com.example.ui.navigation.SocialSphereRoot
import com.example.ui.theme.SocialSphereTheme

class MainActivity : ComponentActivity() {
    private var latestDeepLink by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        latestDeepLink = intent?.data?.toString()

        setContent {
            val themePrefs = remember(applicationContext) { ThemePreferences(applicationContext) }
            val darkMode by themePrefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = true)

            SocialSphereTheme(darkTheme = darkMode) {
                SocialSphereRoot(
                    deepLinkUri = latestDeepLink,
                    themePreferences = themePrefs,
                    darkMode = darkMode
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        latestDeepLink = intent.data?.toString()
    }
}
