package com.akadi.studenthub.ui.navigation

import com.akadi.studenthub.ui.components.OneLineText
import androidx.compose.foundation.layout.BoxWithConstraints
import com.akadi.studenthub.ui.screens.start.Target
import com.akadi.studenthub.ui.screens.start.coachTarget
import kotlin.math.roundToInt
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.ui.theme.AkColor

/** The floating ink pill: a copper capsule glides to the active tab, which shows its name; the rest are icons. */
@Composable
fun InkPillBar(selected: Destination?, onOpen: (Destination) -> Unit) {
    val density = LocalDensity.current
    // Each tab's left edge and width in the row, so the capsule can glide between them.
    val spots = remember { mutableStateMapOf<Destination, Pair<Int, Int>>() }
    val spot = selected?.let { spots[it] }
    val glide = spring<Dp>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow)
    val x by animateDpAsState(with(density) { (spot?.first ?: 0).toDp() }, glide, label = "capsuleX")
    val w by animateDpAsState(with(density) { (spot?.second ?: 0).toDp() }, glide, label = "capsuleW")
    BoxWithConstraints(
        Modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
            .fillMaxWidth()
            .shadow(12.dp, CircleShape)
            .background(AkColor.Inverse, CircleShape)
            .padding(6.dp),
    ) {
        // On a narrow phone the tabs sit closer, so the last one isn't squeezed out.
        val tight = maxWidth < 340.dp
        if (spot != null) Box(Modifier.offset(x = x).width(w).height(52.dp).background(AkColor.Primary, CircleShape))
        Row(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Destination.entries.forEach { dest ->
                val on = dest == selected
                Row(
                    // the open tab takes what the others leave; its name shrinks before they do
                    (if (on) Modifier.weight(1f, fill = false) else Modifier)
                        .height(52.dp)
                        .coachTarget(Target.tab(dest.route))
                        .clip(CircleShape)
                        .onPlaced { spots[dest] = it.positionInParent().x.roundToInt() to it.size.width }
                        .selectable(selected = on, role = Role.Tab, onClick = { onOpen(dest) })
                        // The name is drawn only on the active tab, so the others carry it for screen readers.
                        .then(if (on) Modifier else Modifier.semantics { contentDescription = dest.label })
                        .animateContentSize(tween(300))
                        .padding(horizontal = if (on) (if (tight) 14.dp else 18.dp) else (if (tight) 12.dp else 14.dp)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(dest.icon, contentDescription = null, tint = if (on) AkColor.OnPrimary else AkColor.InverseMuted)
                    if (on) {
                        Spacer(Modifier.width(8.dp))
                        OneLineText(dest.label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = AkColor.OnPrimary, modifier = Modifier.weight(1f, fill = false))
                    }
                }
            }
        }
    }
}
