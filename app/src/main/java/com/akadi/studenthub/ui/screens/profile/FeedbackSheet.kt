package com.akadi.studenthub.ui.screens.profile

import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.sync.FEEDBACK_MESSAGE_MAX
import com.akadi.studenthub.data.sync.FEEDBACK_TITLE_MAX
import com.akadi.studenthub.data.sync.FeedbackReport
import com.akadi.studenthub.data.sync.SyncException
import com.akadi.studenthub.data.sync.feedbackError
import com.akadi.studenthub.ui.components.MorphChip
import com.akadi.studenthub.ui.screens.subject.AkSheet
import com.akadi.studenthub.ui.theme.AkColor
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun FeedbackSheet(onSend: suspend (FeedbackReport) -> Unit, onSent: () -> Unit, onDismiss: () -> Unit) {
    // One id per report, so a retry after a lost reply isn't stored twice.
    val reportUuid by rememberSaveable { mutableStateOf(UUID.randomUUID().toString()) }
    var bug by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var tried by rememberSaveable { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var failure by rememberSaveable { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val report = FeedbackReport(reportUuid, bug, title, message, email)
    val problem = feedbackError(report)

    AkSheet("Send feedback", { if (!sending) onDismiss() }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MorphChip("Feedback", selected = !bug, onClick = { bug = false }, modifier = Modifier.weight(1f), minHeight = 48.dp)
            MorphChip("Bug", selected = bug, onClick = { bug = true }, modifier = Modifier.weight(1f), minHeight = 48.dp)
        }
        Field("Title", title, { title = it.take(FEEDBACK_TITLE_MAX) }, singleLine = true)
        Field(
            if (bug) "What happened, and what did you expect?" else "Your feedback",
            message,
            { message = it.take(FEEDBACK_MESSAGE_MAX) },
            singleLine = false,
            supporting = "${message.length} / $FEEDBACK_MESSAGE_MAX",
        )
        Field(
            "Email for a reply (optional)", email, { email = it }, singleLine = true,
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Email, capitalization = KeyboardCapitalization.None),
        )
        Text(
            "The team sees your title, message and, if you add it, this email. Don't include passwords or grades you'd rather keep private.",
            style = MaterialTheme.typography.bodySmall,
            color = AkColor.Muted,
        )
        val shown = failure ?: problem.takeIf { tried }
        if (shown != null) {
            Text(shown, style = MaterialTheme.typography.bodyMedium, color = AkColor.Error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        Button(
            onClick = {
                tried = true
                if (problem != null) return@Button
                sending = true
                failure = null
                scope.launch {
                    try {
                        onSend(report)
                        onSent()
                    } catch (e: SyncException) {
                        failure = e.message
                    } finally {
                        sending = false
                    }
                }
            },
            enabled = !sending,
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
        ) { Text(if (sending) "Sending…" else if (bug) "Send bug report" else "Send feedback", style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    singleLine: Boolean,
    supporting: String? = null,
    keyboard: KeyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 4,
        supportingText = supporting?.let { { Text(it) } },
        keyboardOptions = keyboard,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AkColor.Primary, focusedLabelColor = AkColor.Primary, cursorColor = AkColor.Primary),
        modifier = Modifier.fillMaxWidth(),
    )
}
