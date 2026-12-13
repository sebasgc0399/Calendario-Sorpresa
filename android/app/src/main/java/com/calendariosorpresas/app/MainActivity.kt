package com.calendariosorpresas.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.calendariosorpresas.app.auth.LoginScreen
import com.calendariosorpresas.app.auth.rememberCurrentUser
import com.calendariosorpresas.app.calendar.CalendarScreen
import com.calendariosorpresas.app.notifications.NoticeSetup
import com.calendariosorpresas.app.sound.AppSounds
import com.calendariosorpresas.app.ui.theme.AppFrameTheme

// The navigation bar scrims of androidx.activity's enableEdgeToEdge() defaults
// (internal there), shown behind three-button navigation.
private val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // U4.1: the app's five sounds load at its start, once per process.
        AppSounds.load(this)
        showBarsFor(darkPalette = false)
        setContent {
            // The Scaffold paints the strips behind the system bars with the
            // shown calendar's palette (AppFrameTheme follows it).
            AppFrameTheme { palette ->
                LaunchedEffect(palette.isDark) { showBarsFor(palette.isDark) }
                val user = rememberCurrentUser()
                NoticeSetup(uid = user?.uid)
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    // Scaffold's padding covers the system bars but not the keyboard:
                    // imePadding() lifts the content above an open keyboard, minus the
                    // navigation bar space that the Scaffold padding already took.
                    val content = Modifier
                        .padding(padding)
                        .consumeWindowInsets(padding)
                        .imePadding()
                    if (user == null) {
                        LoginScreen(content)
                    } else {
                        CalendarScreen(user, content)
                    }
                }
            }
        }
    }

    /**
     * Edge to edge, with the bars' icons light on a dark palette and dark on a
     * light one, whatever the phone's own dark mode says.
     */
    private fun showBarsFor(darkPalette: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkPalette },
            navigationBarStyle = SystemBarStyle.auto(LightScrim, DarkScrim) { darkPalette },
        )
    }
}
