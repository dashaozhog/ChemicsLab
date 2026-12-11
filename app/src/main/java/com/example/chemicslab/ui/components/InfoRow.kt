package com.example.chemicslab.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.example.chemicslab.ui.theme.ChemicsLabTheme

/** Label + value pair for the details screen. */
@Composable
fun InfoRow(
    modifier: Modifier = Modifier,
    label: String,
    value: String
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@LightDarkPreviews
@Composable
private fun InfoRowPreview() {
    ChemicsLabTheme {
        Surface {
            InfoRow(label = "Duration", value = "30 min")
        }
    }
}
