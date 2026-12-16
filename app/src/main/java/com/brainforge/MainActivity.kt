package com.brainforge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.brainforge.data.ReminderScheduler
import com.brainforge.data.ThemeMode
import com.brainforge.ui.BrainForgeNav
import com.brainforge.ui.theme.BrainForgeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as BrainForgeApp).repository
        setContent {
            val settings by repo.observeSettings().collectAsState(initial = null)
            val themeMode = settings?.themeMode ?: ThemeMode.SYSTEM
            LaunchedEffect(settings?.remindersEnabled, settings?.reminderHour, settings?.reminderMinute) {
                val s = settings ?: return@LaunchedEffect
                if (s.remindersEnabled) {
                    ReminderScheduler.schedule(this@MainActivity, s.reminderHour, s.reminderMinute)
                } else {
                    ReminderScheduler.cancel(this@MainActivity)
                }
            }
            BrainForgeTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    BrainForgeNav(repository = repo)
                }
            }
        }
    }
}
