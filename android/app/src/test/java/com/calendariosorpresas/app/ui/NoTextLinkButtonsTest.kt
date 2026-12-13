package com.calendariosorpresas.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The UX batch's guard (F10): no screen goes back to a text-link action or to
 * Material's own alert dialog. Every action is one of the button set, and
 * every dialog is PaperDialog.
 */
class NoTextLinkButtonsTest {
    private val banned = Regex("""\b(TextButton|AlertDialog)\(""")

    private fun bannedLines(text: String): List<Int> =
        text.lines().mapIndexedNotNull { index, line -> (index + 1).takeIf { banned.containsMatchIn(line) } }

    @Test
    fun theGuardFindsATextButtonOrAnAlertDialogAndNothingElse() {
        val sample = """
            TextButton(onClick = {}) { Text("Más tarde") }
            SecondaryButton(text = "Más tarde", onClick = {})
            AlertDialog(onDismissRequest = {})
            PaperDialog(title = "¿Quitar?", text = null, onDismissRequest = {}) {}
        """.trimIndent()
        assertEquals(listOf(1, 3), bannedLines(sample))
    }

    @Test
    fun noMainSourceUsesATextButtonOrAMaterialAlertDialog() {
        // Unit tests run from the module's directory (android/app).
        val sources = File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("no main sources found from ${File(".").absolutePath}", sources.isNotEmpty())
        val offenders = sources.flatMap { file -> bannedLines(file.readText()).map { "${file.path}:$it" } }
        assertEquals(emptyList<String>(), offenders)
    }
}
