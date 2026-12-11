package com.akadi.studenthub.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.ui.theme.AkColor

/** +1 when [to] sits right of [from] in the bar, -1 when left, 0 when either isn't a tab. */
fun tabDirection(from: String?, to: String?): Int {
    val a = Destination.entries.indexOfFirst { it.route == from }
    val b = Destination.entries.indexOfFirst { it.route == to }
    return if (a < 0 || b < 0) 0 else b.compareTo(a)
}

/** The floating ink pill: the active tab grows into a copper capsule with its name; the rest are icons. */
@Composable
fun InkPillBar(selected: Destination?, onOpen: (Destination) -> Unit) {
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .fillMaxWidth()
            .shadow(12.dp, CircleShape)
            .background(AkColor.Inverse, CircleShape)
            .padding(6.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Destination.entries.forEach { dest ->
            val on = dest == selected
            val fill by animateColorAsState(if (on) AkColor.Primary else Color.Transparent, tween(250), label = "tab")
            Row(
                Modifier
                    .height(52.dp)
                    .clip(CircleShape)
                    .background(fill)
                    .selectable(selected = on, role = Role.Tab, onClick = { onOpen(dest) })
                    // The name is drawn only on the active tab, so the others carry it for screen readers.
                    .then(if (on) Modifier else Modifier.semantics { contentDescription = dest.label })
                    .animateContentSize(tween(250))
                    .padding(horizontal = if (on) 18.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(dest.icon, contentDescription = null, tint = if (on) AkColor.OnPrimary else AkColor.InverseMuted)
                if (on) {
                    Spacer(Modifier.width(8.dp))
                    Text(dest.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = AkColor.OnPrimary, maxLines = 1)
                }
            }
        }
    }
}
