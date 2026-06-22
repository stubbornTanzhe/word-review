package com.example.wordreview.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.wordreview.domain.model.ContextLine

@Composable
fun SentenceCard(
    title: String,
    body: String,
    speaker: String? = null,
    contextLines: List<ContextLine> = emptyList(),
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
        ),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            if (!speaker.isNullOrBlank()) {
                Text(
                    "说话人：$speaker",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            if (body.isNotBlank()) {
                Text(
                    body,
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (contextLines.isNotEmpty()) {
                Text(
                    "上下文：",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
                contextLines.take(5).forEach { line ->
                    Text(
                        "${line.speaker.ifBlank { "·" }}: ${line.text}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}
