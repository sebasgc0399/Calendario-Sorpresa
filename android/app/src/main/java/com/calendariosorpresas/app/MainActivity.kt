package com.calendariosorpresas.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.calendariosorpresas.app.auth.LoginScreen
import com.calendariosorpresas.app.auth.rememberCurrentUser
import com.calendariosorpresas.app.calendar.CalendarScreen
import com.calendariosorpresas.app.notifications.NoticeSetup
import com.calendariosorpresas.app.ui.theme.CalendarioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CalendarioTheme {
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
}
