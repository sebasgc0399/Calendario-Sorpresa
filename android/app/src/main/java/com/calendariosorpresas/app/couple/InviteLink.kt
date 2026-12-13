package com.calendariosorpresas.app.couple

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import java.net.URI
import java.net.URISyntaxException

// The invitation's link (U3.5): https on the Firebase Hosting default domain,
// path /i/{code}. Hosting serves its page there (the contract's L3), and the
// manifest's App Links filter hands the same link to MainActivity.

/** The Firebase Hosting default domain: it serves the invitation's page and assetlinks.json. */
const val INVITE_LINK_HOST = "calendario-sorpresa.web.app"

/** The path an invitation's code follows. */
private const val INVITE_PATH = "/i/"

/** The link that opens the invitation for [code] (stored: uppercase, no separator). */
fun inviteLink(code: String): String = "https://$INVITE_LINK_HOST$INVITE_PATH$code"

/**
 * The stored code a link names, or null when it names none: an https link to
 * [INVITE_LINK_HOST] whose path is /i/{code}, with or without a trailing
 * slash, and whose code [parseInviteCode] accepts (any case, the separator
 * ignored, exactly 8 characters of the alphabet). The query and the fragment
 * are ignored.
 */
fun inviteCodeFromLink(link: String?): String? {
    if (link.isNullOrBlank()) return null
    val uri = try {
        URI(link.trim())
    } catch (e: URISyntaxException) {
        return null
    }
    if (!"https".equals(uri.scheme, ignoreCase = true) || !INVITE_LINK_HOST.equals(uri.host, ignoreCase = true)) return null
    val path = uri.path ?: return null
    if (!path.startsWith(INVITE_PATH)) return null
    val segment = path.removePrefix(INVITE_PATH).removeSuffix("/")
    if ('/' in segment) return null
    return parseInviteCode(segment)
}

/**
 * The code an activity starts with: on a fresh start, the one its launching
 * link brought ([launchedWith]); when [restoring] (a recreation, or a process
 * death during sign-in), only the one it [saved], because the launching
 * intent comes back with it and its code may have been taken already.
 */
fun startingInviteCode(restoring: Boolean, saved: String?, launchedWith: String?): String? =
    if (restoring) saved else launchedWith

/**
 * The code a link brought, waiting for the pairing screens to take it: kept
 * through sign-in, and by the activity's saved state through a process death.
 * A newer link replaces it.
 */
@Stable
class InviteLinkInbox(initial: String? = null) {
    var code: String? by mutableStateOf(initial)
        private set

    fun receive(code: String) {
        this.code = code
    }

    /** The waiting code, which is gone from here once taken. */
    fun take(): String? = code.also { code = null }
}

/** The activity's [InviteLinkInbox]; null where nothing provides one (previews). */
val LocalInviteLinkInbox = staticCompositionLocalOf<InviteLinkInbox?> { null }
