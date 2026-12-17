package com.akadi.studenthub.data.legal

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.time.Instant

/** The version of the bundled Terms of Use and Privacy Policy; change it whenever either document changes. */
const val LEGAL_VERSION = "2026-12-11-draft"

/**
 * What a student agreed to before creating an account. Each part is its own unticked choice, because the
 * Data Privacy Act needs consent that is specific, and grades count as sensitive (education) information.
 */
data class Consent(val terms: Boolean = false, val records: Boolean = false, val age: Boolean = false) {
    val complete get() = terms && records && age

    /** Saved as Supabase user metadata when the account is created, as the record of consent. */
    fun record(now: Instant = Instant.now()): JsonObject {
        check(complete) { "consent is incomplete" }
        return buildJsonObject {
            put("terms_version", LEGAL_VERSION)
            put("privacy_version", LEGAL_VERSION)
            put("records_backup", true)
            put("age", "adult_or_guardian_agreed")
            put("consented_at", now.toString())
            put("source", "android")
        }
    }
}
