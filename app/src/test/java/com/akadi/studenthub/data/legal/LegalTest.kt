package com.akadi.studenthub.data.legal

import com.akadi.studenthub.data.auth.Http
import com.akadi.studenthub.data.auth.SupabaseAuth
import com.akadi.studenthub.ui.screens.profile.LegalBlock
import com.akadi.studenthub.ui.screens.profile.parseLegal
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.time.Instant

class LegalTest {
    @Test
    fun consentNeedsEveryPart() {
        assertFalse(Consent(terms = true, records = true).complete)
        assertFalse(Consent(terms = true, age = true).complete)
        assertTrue(Consent(true, true, true).complete)
        try {
            Consent(terms = true).record()
            fail("an incomplete consent must not be recorded")
        } catch (_: IllegalStateException) {
        }
    }

    @Test
    fun theRecordSaysWhatWasAgreedAndWhen() {
        val record = Consent(true, true, true).record(Instant.parse("2026-12-11T08:00:00Z"))
        assertEquals(LEGAL_VERSION, record.getValue("terms_version").jsonPrimitive.content)
        assertEquals(LEGAL_VERSION, record.getValue("privacy_version").jsonPrimitive.content)
        assertEquals("2026-12-11T08:00:00Z", record.getValue("consented_at").jsonPrimitive.content)
        assertEquals("true", record.getValue("records_backup").jsonPrimitive.content)
    }

    @Test
    fun theConsentGoesWithTheFirstCodeRequest() = runTest {
        var body = ""
        val auth = SupabaseAuth("https://auth.test", "key", Http { _, _, _, b -> body = b!!; 200 to "{}" })
        auth.sendCode("sam@example.com", Consent(true, true, true).record())
        val sent = Json.parseToJsonElement(body).jsonObject
        assertEquals(LEGAL_VERSION, sent.getValue("data").jsonObject.getValue("consent").jsonObject.getValue("terms_version").jsonPrimitive.content)
        auth.sendCode("sam@example.com")
        assertFalse("data" in Json.parseToJsonElement(body).jsonObject)
    }

    @Test
    fun bundledDocumentsMatchTheVersionTheAppRecords() {
        listOf("terms-of-use.md", "privacy-policy.md").forEach { name ->
            val text = File("src/main/assets/legal/$name").readText()
            assertTrue("$name must say Version ${LEGAL_VERSION.removeSuffix("-draft")}; bump LEGAL_VERSION with the text",
                text.contains("Version ${LEGAL_VERSION.removeSuffix("-draft")}"))
        }
    }

    @Test
    fun wrappedLinesJoinTheirParagraphOrBullet() {
        val blocks = parseLegal("## Part\nFirst half\nsecond half.\n\nNew paragraph.\n- A bullet\n  that wraps.\n- Next bullet\n| A | B |\nAfter the table.")
        assertEquals(
            listOf(
                LegalBlock.Heading("Part", 2), LegalBlock.Para("First half second half."), LegalBlock.Para("New paragraph."),
                LegalBlock.Bullet("A bullet that wraps."), LegalBlock.Bullet("Next bullet"), LegalBlock.Bullet("A · B"),
                LegalBlock.Para("After the table."),
            ),
            blocks,
        )
    }

    @Test
    fun theSmallMarkdownSubsetParses() {
        val blocks = parseLegal("# Title\n\n## Part\n- **One** point\n| A | B |\n| --- | --- |\n| x | y |\nPlain text.")
        assertEquals(
            listOf(
                LegalBlock.Heading("Title", 1), LegalBlock.Heading("Part", 2), LegalBlock.Bullet("One point"),
                LegalBlock.Bullet("A · B"), LegalBlock.Bullet("x · y"), LegalBlock.Para("Plain text."),
            ),
            blocks,
        )
    }
}
