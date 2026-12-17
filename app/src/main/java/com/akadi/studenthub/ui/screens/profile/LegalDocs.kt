package com.akadi.studenthub.ui.screens.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import com.akadi.studenthub.ui.components.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.akadi.studenthub.ui.theme.AkColor

/** The Terms and Privacy Policy, bundled so they can be read offline; the specs repo keeps the same text. */
enum class LegalDoc(val title: String, val asset: String) {
    Terms("Terms of Use", "legal/terms-of-use.md"),
    Privacy("Privacy Policy", "legal/privacy-policy.md"),
}

/** One block of a bundled document, from a deliberately small Markdown subset: headings, bullets, tables, text. */
sealed interface LegalBlock {
    data class Heading(val text: String, val level: Int) : LegalBlock
    data class Bullet(val text: String) : LegalBlock
    data class Para(val text: String) : LegalBlock
}

fun parseLegal(markdown: String): List<LegalBlock> {
    val blocks = mutableListOf<LegalBlock>()
    // The documents wrap at a fixed width: a line that isn't a new block carries on the paragraph or bullet above it.
    var open = false
    markdown.lines().forEach { raw ->
        val line = raw.trim().replace("**", "")
        when {
            line.isEmpty() -> open = false
            line.startsWith("#") -> {
                blocks += LegalBlock.Heading(line.trimStart('#').trim(), line.takeWhile { it == '#' }.length)
                open = false
            }
            line.startsWith("- ") -> {
                blocks += LegalBlock.Bullet(line.removePrefix("- "))
                open = true
            }
            // Table rows read as "cell · cell · cell"; the separator row is dropped.
            line.startsWith("|") -> {
                line.trim('|').split("|").map(String::trim)
                    .takeUnless { cells -> cells.all { c -> c.all { it == '-' || it == ' ' || it == ':' } } }
                    ?.let { blocks += LegalBlock.Bullet(it.joinToString(" · ")) }
                open = false
            }
            open -> blocks[blocks.lastIndex] = when (val last = blocks.last()) {
                is LegalBlock.Bullet -> last.copy(text = "${last.text} $line")
                is LegalBlock.Para -> last.copy(text = "${last.text} $line")
                is LegalBlock.Heading -> last
            }
            else -> {
                blocks += LegalBlock.Para(line)
                open = true
            }
        }
    }
    return blocks
}

@Composable
fun LegalDocDialog(doc: LegalDoc, onClose: () -> Unit) {
    val context = LocalContext.current
    val blocks = remember(doc) { parseLegal(context.assets.open(doc.asset).bufferedReader().use { it.readText() }) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(AkColor.Bg).safeDrawingPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Close", style = MaterialTheme.typography.labelLarge, color = AkColor.Primary)
                }
            }
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                blocks.forEach { block ->
                    when (block) {
                        is LegalBlock.Heading -> Text(
                            block.text,
                            style = if (block.level == 1) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                        )
                        is LegalBlock.Bullet -> Row {
                            Text("•  ", style = MaterialTheme.typography.bodyMedium)
                            Text(block.text, style = MaterialTheme.typography.bodyMedium)
                        }
                        is LegalBlock.Para -> Text(block.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

/** A whole-row checkbox: the label is part of the touch target and read with the box's state. */
@Composable
internal fun ConsentBox(checked: Boolean, onChange: (Boolean) -> Unit, label: String) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = AkColor.Primary))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(start = 12.dp))
    }
}
