package com.akadi.studenthub.ui.screens.profile

import androidx.compose.runtime.remember
import com.akadi.studenthub.ui.components.shake
import com.akadi.studenthub.ui.components.Sfx
import com.akadi.studenthub.ui.components.LocalSfx
import com.akadi.studenthub.data.legal.Consent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.akadi.studenthub.ui.components.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import com.akadi.studenthub.ui.components.TextButton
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

/**
 * Email one-time-code sign-in: enter email, get a code, type it in. [create] starts with the
 * agreements a new account needs; someone signing in to their own goes straight to the email.
 */
@Composable
fun SignInSheet(account: Account, create: Boolean, onDismiss: () -> Unit) {
    var creating by rememberSaveable { mutableStateOf(create) }
    var email by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    var codeSent by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var resendIn by rememberSaveable { mutableIntStateOf(0) }
    var terms by rememberSaveable { mutableStateOf(false) }
    var records by rememberSaveable { mutableStateOf(false) }
    var age by rememberSaveable { mutableStateOf(false) }
    var reading by rememberSaveable { mutableStateOf<LegalDoc?>(null) }
    // Agreeing comes first, on its own step, so it's read rather than skimmed past on the way to the email field.
    var agreed by rememberSaveable { mutableStateOf(false) }
    val consent = Consent(terms, records, age)
    val scope = rememberCoroutineScope()

    LaunchedEffect(resendIn) {
        if (resendIn > 0) {
            delay(1_000)
            resendIn -= 1
        }
    }

    var fails by rememberSaveable { mutableIntStateOf(0) }
    val sfx = LocalSfx.current
    fun fail(message: String?) {
        error = message
        fails++
        sfx(Sfx.Error)
    }

    fun run(action: suspend () -> Unit) {
        busy = true
        error = null
        scope.launch {
            try {
                action()
            } catch (e: AuthException) {
                fail(e.message)
            } finally {
                busy = false
            }
        }
    }

    fun send() {
        if (!validEmail(email)) {
            fail("Enter a valid email address.")
            return
        }
        if (creating && !consent.complete) {
            fail("Tick all three boxes to create an account.")
            return
        }
        run {
            account.sendCode(email, if (creating) consent.record() else null)
            codeSent = true
            code = ""
            resendIn = 60
        }
    }

    val title = when {
        codeSent -> "Check your email"
        !creating -> "Welcome back"
        agreed -> "Your email"
        else -> "Create an account"
    }
    AkSheet(title, onDismiss) {
        if (creating && !agreed) {
            Text(
                "An Akadi account backs up your semesters, subjects, grades, tasks and focus sessions to Akadi's server, " +
                    "run on Supabase, so they sync between phones. Your email is used only to sign you in. No ads, no " +
                    "tracking. You can delete the account and its backup in Profile, under Settings, at any time.\n\n" +
                    "What you made as a guest stays on this phone, apart from the account, and comes back when you sign out.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { reading = LegalDoc.Terms }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Read the Terms", color = AkColor.Primary)
                }
                TextButton(onClick = { reading = LegalDoc.Privacy }, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Read the Privacy Policy", color = AkColor.Primary)
                }
            }
            ConsentBox(terms, { terms = it }, "I agree to the Terms of Use and the Privacy Policy.")
            ConsentBox(records, { records = it }, "I agree that Akadi keeps my grades and other school records on its server to back them up and sync them.")
            ConsentBox(age, { age = it }, "I'm 18 or older, or my parent or guardian has agreed to this.")
            PrimaryButton("Continue", enabled = consent.complete) { agreed = true }
            TextButton(onClick = { creating = false; error = null }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("I already have an account", color = AkColor.Primary)
            }
        } else if (!codeSent) {
            Text(
                if (creating) "We'll email you a one-time code to finish creating your account. There's no password."
                else "Enter the email you signed up with. We'll send you a one-time code. There's no password.",
                style = MaterialTheme.typography.bodyMedium,
            )
            AuthField(
                "Email", email, { email = it; error = null }, error,
                KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                KeyboardActions(onSend = { send() }),
                fails,
            )
            PrimaryButton(if (busy) "Sending…" else "Send code", enabled = !busy) { send() }
            TextButton(
                onClick = { if (creating) agreed = false else creating = true; error = null },
                enabled = !busy,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text(if (creating) "Back to the terms" else "New here? Create an account", color = AkColor.Primary) }
        } else {
            Text("Enter the code we sent to ${email.trim()}.", style = MaterialTheme.typography.bodyMedium)
            AuthField(
                "Code", code, { v -> code = v.filter(Char::isDigit).take(10); error = null }, error,
                KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                KeyboardActions(onDone = { if (validCode(code)) run { account.verify(email, code); onDismiss() } }),
                fails,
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
    reading?.let { LegalDocDialog(it, onClose = { reading = null }) }
}

@Composable
private fun AuthField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    error: String?,
    keyboard: KeyboardOptions,
    actions: KeyboardActions,
    fails: Int,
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
        modifier = Modifier.fillMaxWidth().shake(if (error != null) fails else 0),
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
