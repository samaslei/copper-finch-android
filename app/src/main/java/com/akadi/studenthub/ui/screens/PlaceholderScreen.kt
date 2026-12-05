package com.akadi.studenthub.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.akadi.studenthub.ui.navigation.Destination
import com.akadi.studenthub.ui.theme.AkadiTheme
import com.akadi.studenthub.ui.theme.AkColor
import com.akadi.studenthub.ui.theme.CfSpace

/** Temporary screen until the approved designs for each destination land. */
@Composable
fun PlaceholderScreen(destination: Destination, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(CfSpace.S6),
        verticalArrangement = Arrangement.spacedBy(CfSpace.S4),
    ) {
        Text(destination.label, style = MaterialTheme.typography.displayMedium)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = AkColor.SurfaceLow),
        ) {
            Text(
                "Coming in the next build. The approved B3 design is ready for it.",
                modifier = Modifier.padding(CfSpace.S6),
                style = MaterialTheme.typography.bodyLarge,
                color = AkColor.Muted,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PlaceholderPreview() {
    AkadiTheme { PlaceholderScreen(Destination.Home) }
}
