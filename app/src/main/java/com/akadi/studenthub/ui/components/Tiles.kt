package com.akadi.studenthub.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.akadi.studenthub.ui.theme.AkColor

/** A bento tile: a rounded block that is a button when it has [onClick]. */
@Composable
fun Tile(
    modifier: Modifier = Modifier,
    color: Color = AkColor.SurfaceLow,
    contentColor: Color = AkColor.Ink,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val body = @Composable { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content) }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.squeeze(0.97f), shape = shape, color = color, contentColor = contentColor) { body() }
    } else {
        Surface(modifier = modifier, shape = shape, color = color, contentColor = contentColor) { body() }
    }
}

/** The dashed "add" tile that ends a grid or list, in place of a floating button. */
@Composable
fun AddTile(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, minHeight: Dp = 56.dp) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = minHeight).semantics { contentDescription = label },
        shape = RoundedCornerShape(24.dp),
        color = Color.Transparent,
        contentColor = AkColor.Primary,
        border = BorderStroke(1.5.dp, AkColor.Outline),
    ) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Add, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}
