package com.calendariosorpresas.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.calendariosorpresas.app.auth.LoginScreen
import com.calendariosorpresas.app.auth.rememberCurrentUser
import com.calendariosorpresas.app.calendar.CalendarScreen
import com.calendariosorpresas.app.ui.theme.CalendarioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CalendarioTheme {
                val user = rememberCurrentUser()
                Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                    val content = Modifier.padding(padding)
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
