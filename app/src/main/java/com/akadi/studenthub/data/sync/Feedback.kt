package com.akadi.studenthub.data.sync

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** A report for POST /api/feedback. [reportUuid] stays the same across retries so a resend isn't stored twice. */
data class FeedbackReport(
    val reportUuid: String,
    val bug: Boolean,
    val title: String,
    val message: String,
    val contactEmail: String,
)

const val FEEDBACK_TITLE_MAX = 200
const val FEEDBACK_MESSAGE_MAX = 2000

/** Why this report can't be sent yet, or null; the same limits the API checks. */
fun feedbackError(report: FeedbackReport): String? = when {
    report.title.isBlank() -> "Add a short title."
    report.title.trim().length > FEEDBACK_TITLE_MAX -> "Keep the title under $FEEDBACK_TITLE_MAX characters."
    report.message.isBlank() -> "Tell us what happened."
    report.message.trim().length > FEEDBACK_MESSAGE_MAX -> "Keep the message under $FEEDBACK_MESSAGE_MAX characters."
    report.contactEmail.isNotBlank() && !validReplyEmail(report.contactEmail.trim()) -> "Enter an email address, or leave it empty."
    else -> null
}

private fun validReplyEmail(email: String) = email.length <= 254 && Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+").matches(email)

suspend fun AkadiApi.sendFeedback(report: FeedbackReport) {
    val body = buildJsonObject {
        put("report_uuid", report.reportUuid)
        put("category", if (report.bug) "bug" else "feedback")
        put("title", report.title.trim())
        put("message", report.message.trim())
        report.contactEmail.trim().takeIf { it.isNotEmpty() }?.let { put("contact_email", it) }
    }
    val status = try {
        post("/api/feedback", body).first
    } catch (e: SyncException) {
        // Keep sign-in messages; the rest talk about sync, which would confuse here.
        if (e.message?.contains("Sign in") == true) throw e
        throw SyncException("Your report wasn't sent. Check your connection and try again.")
    }
    if (status !in 200..299) throw SyncException("Your report wasn't sent. Try again.")
}
