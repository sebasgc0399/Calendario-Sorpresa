package com.calendariosorpresas.app

import android.content.Intent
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import com.calendariosorpresas.app.auth.LoginScreen
import com.calendariosorpresas.app.auth.loginInvitationLine
import com.calendariosorpresas.app.auth.rememberCurrentUser
import com.calendariosorpresas.app.calendar.CalendarScreen
import com.calendariosorpresas.app.couple.InviteLinkInbox
import com.calendariosorpresas.app.couple.LocalInviteLinkInbox
import com.calendariosorpresas.app.couple.PairedInviteLink
import com.calendariosorpresas.app.couple.inviteCodeFromLink
import com.calendariosorpresas.app.couple.startingInviteCode
import com.calendariosorpresas.app.notifications.NoticeSetup
import com.calendariosorpresas.app.sound.AppSounds
import com.calendariosorpresas.app.ui.theme.AppFrameTheme

// The navigation bar scrims of androidx.activity's enableEdgeToEdge() defaults
// (internal there), shown behind three-button navigation.
private val LightScrim = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DarkScrim = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

/** The saved state's key for a link's code that the pairing screens have not taken yet. */
private const val PENDING_INVITE_CODE = "pendingInviteCode"

/** The invitation code this intent's link brings (U3.5), or null when it brings none. */
private fun Intent?.inviteCode(): String? =
    this?.takeIf { it.action == Intent.ACTION_VIEW }?.dataString?.let(::inviteCodeFromLink)

class MainActivity : ComponentActivity() {
    // A link's code, kept through sign-in until the pairing screens take it.
    private val inviteLink = InviteLinkInbox()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // U4.1: the app's five sounds load at its start, once per process.
        AppSounds.load(this)
        // A cold start reads its link; a recreation (a process death during sign-in included)
        // keeps only the code it saved, since its launching intent comes back with it.
        startingInviteCode(
            restoring = savedInstanceState != null,
            saved = savedInstanceState?.getString(PENDING_INVITE_CODE),
            launchedWith = intent.inviteCode(),
        )?.let(inviteLink::receive)
        showBarsFor(darkPalette = false)
        setContent {
            // The Scaffold paints the strips behind the system bars with the
            // shown calendar's palette (AppFrameTheme follows it).
            AppFrameTheme { palette ->
                LaunchedEffect(palette.isDark) { showBarsFor(palette.isDark) }
                val user = rememberCurrentUser()
                NoticeSetup(uid = user?.uid)
                CompositionLocalProvider(LocalInviteLinkInbox provides inviteLink) {
                    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                        // Scaffold's padding covers the system bars but not the keyboard:
                        // imePadding() lifts the content above an open keyboard, minus the
                        // navigation bar space that the Scaffold padding already took.
                        val content = Modifier
                            .padding(padding)
                            .consumeWindowInsets(padding)
                            .imePadding()
                        if (user == null) {
                            LoginScreen(content, invitationLine = loginInvitationLine(inviteLink.code))
                        } else {
                            // An unpaired user's code opens P3 in the pairing screens; a paired one's is answered here.
                            CalendarScreen(user, content)
                            PairedInviteLink(user)
                        }
                    }
                }
            }
        }
    }

    /** A link opened while the app is up (singleTop): its code replaces any waiting one. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.inviteCode()?.let(inviteLink::receive)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        inviteLink.code?.let { outState.putString(PENDING_INVITE_CODE, it) }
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
