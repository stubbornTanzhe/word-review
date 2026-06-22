package com.example.wordreview.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.wordreview.domain.model.Rating

@Composable
fun RatingBar(
    enabled: Boolean,
    onRate: (Rating) -> Unit,
    onSkip: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RateButton(Rating.AGAIN, enabled, onRate)
        RateButton(Rating.HARD, enabled, onRate)
        RateButton(Rating.GOOD, enabled, onRate)
        RateButton(Rating.EASY, enabled, onRate)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        OutlinedButton(onClick = onSkip, enabled = enabled) { Text("跳过") }
    }
}

@Composable
private fun RowScope.RateButton(
    rating: Rating,
    enabled: Boolean,
    onRate: (Rating) -> Unit,
) {
    Button(
        onClick = { onRate(rating) },
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(
            containerColor = when (rating) {
                Rating.AGAIN -> MaterialTheme.colorScheme.errorContainer
                Rating.HARD -> MaterialTheme.colorScheme.tertiaryContainer
                Rating.GOOD -> MaterialTheme.colorScheme.primaryContainer
                Rating.EASY -> MaterialTheme.colorScheme.secondaryContainer
            },
            contentColor = when (rating) {
                Rating.AGAIN -> MaterialTheme.colorScheme.onErrorContainer
                Rating.HARD -> MaterialTheme.colorScheme.onTertiaryContainer
                Rating.GOOD -> MaterialTheme.colorScheme.onPrimaryContainer
                Rating.EASY -> MaterialTheme.colorScheme.onSecondaryContainer
            },
        ),
        modifier = Modifier.weight(1f),
    ) {
        Text(label(rating))
    }
}

private fun label(rating: Rating): String = when (rating) {
    Rating.AGAIN -> "不会"
    Rating.HARD -> "有点会"
    Rating.GOOD -> "会了"
    Rating.EASY -> "太简单"
}
