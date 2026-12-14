package com.calendariosorpresas.app.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * The OAuth client that Google sign-in asks Google for: in every build but
 * the emulator mode it is google-services.json's own, through an alias of
 * `default_web_client_id`; the emulator mode's resources replace it with an
 * id that names no real client, so an emulator build never reaches Google
 * with the real one.
 */
class GoogleSignInClientIdTest {
    // Unit tests run from the module's directory (android/app).
    private fun strings(path: String): Map<String, String> {
        val file = File(path)
        assertTrue("missing ${file.absolutePath}", file.isFile)
        val nodes = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("string")
        return (0 until nodes.length).associate { index ->
            val node = nodes.item(index)
            node.attributes.getNamedItem("name").nodeValue to node.textContent.trim()
        }
    }

    @Test
    fun `the app's client id is exactly an alias of google-services' default_web_client_id`() {
        assertEquals(
            "@string/default_web_client_id",
            strings("src/main/res/values/strings.xml")["google_sign_in_client_id"],
        )
    }

    @Test
    fun `Google sign-in asks for the alias, not default_web_client_id itself`() {
        val source = File("src/main/java/com/calendariosorpresas/app/auth/GoogleSignIn.kt").readText()
        assertTrue(source.contains("R.string.google_sign_in_client_id"))
        assertFalse(source.contains("R.string.default_web_client_id"))
    }

    @Test
    fun `the emulator mode replaces it with an id that names no real client`() {
        val fake = strings("src/debug/emulators/res/values/emulators.xml")["google_sign_in_client_id"]
        assertEquals("000000000000-emulators.apps.googleusercontent.com", fake)
    }
}
