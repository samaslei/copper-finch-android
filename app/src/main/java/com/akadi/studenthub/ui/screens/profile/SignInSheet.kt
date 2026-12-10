package com.akadi.studenthub.ui.screens.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.data.auth.Account
import com.akadi.studenthub.data.auth.AuthException
import com.akadi.studenthub.ui.screens.subject.AkSheet
import com.akadi.studenthub.ui.theme.AkColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

/** Codes are 6 digits by default; Supabase allows projects to use up to 10. */
internal fun validCode(code: String) = code.length in 6..10 && code.all(Char::isDigit)
internal fun validEmail(email: String) = EMAIL.matches(email.trim())

/** Email one-time-code sign-in: enter email, get a code, type it in. */
@Composable
fun SignInSheet(account: Account, onDismiss: () -> Unit) {
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var codeSent by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by rememberSaveable { mutableStateOf(false) }
    var resendIn by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(resendIn) {
        if (resendIn > 0) {
            delay(1_000)
            resendIn -= 1
        }
    }

    fun run(action: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (e: AuthException) {
                error = e.message
            } finally {
                busy = false
            }
        }
    }

    fun send() {
        if (!validEmail(email)) {
            error = "Enter a valid email address."
            return
        }
        run {
            account.sendCode(email)
            codeSent = true
            code = ""
            resendIn = 60
        }
    }

    AkSheet(if (codeSent) "Check your email" else "Sign in", onDismiss) {
        if (!codeSent) {
            Text(
                "We'll email you a one-time code. There's no password. Signing in backs up the records on this " +
                    "phone to your Akadi account and keeps them in sync. Akadi uses your email only to sign you in, " +
                    "and you can delete the account and its backup at any time.",
                style = MaterialTheme.typography.bodyMedium,
            )
            AuthField(
                "Email", email, { email = it; error = null }, error,
                KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                KeyboardActions(onSend = { send() }),
            )
            PrimaryButton(if (busy) "Sending…" else "Send code", enabled = !busy) { send() }
        } else {
            Text("Enter the code we sent to ${email.trim()}.", style = MaterialTheme.typography.bodyMedium)
            AuthField(
                "Code", code, { v -> code = v.filter(Char::isDigit).take(10); error = null }, error,
                KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                KeyboardActions(onDone = { if (validCode(code)) run { account.verify(email, code); onDismiss() } }),
            )
            PrimaryButton(if (busy) "Checking…" else "Verify", enabled = !busy && validCode(code)) {
                run {
                    account.verify(email, code)
                    onDismiss()
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { send() }, enabled = !busy && resendIn == 0, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (resendIn > 0) "Resend in ${resendIn}s" else "Resend code")
                }
                TextButton(onClick = { codeSent = false; error = null }, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Change email")
                }
            }
        }
    }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    keyboard: KeyboardOptions,
    actions: KeyboardActions,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) } },
        keyboardOptions = keyboard,
        keyboardActions = actions,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AkColor.Primary, focusedLabelColor = AkColor.Primary, cursorColor = AkColor.Primary),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun PrimaryButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = AkColor.Primary),
    ) { Text(label, style = MaterialTheme.typography.labelLarge) }
}
