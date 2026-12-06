package com.nicolastorreio.logme.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nicolastorreio.logme.ui.theme.Hairline
import java.util.Locale

/** Title of a group of fields in a form, in capitals. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(Locale.getDefault()), style = MaterialTheme.typography.titleSmall, modifier = modifier)
}

/** A short explanation under a field or a group. */
@Composable
fun Hint(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.bodySmall, modifier = modifier)
}

/** An error: with no red to use, it is an inverted block. */
@Composable
fun ErrorText(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.background(scheme.onSurface).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = scheme.surface, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = scheme.surface)
    }
}

private val ButtonPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)

/** The main action of a screen: a solid ink block. */
@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        contentPadding = ButtonPadding,
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        Text(text)
    }
}

/** A second action next to or under a [PrimaryButton]: the same block, as an outline. */
@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(Hairline, MaterialTheme.colorScheme.outline),
        contentPadding = ButtonPadding,
        modifier = modifier.heightIn(min = 52.dp),
    ) {
        Text(text)
    }
}

/** The ink frame of a dialog or a menu: without shadows or tints, it is what separates it from the page. */
@Composable
fun Modifier.framed(): Modifier = border(Hairline, MaterialTheme.colorScheme.outline)
